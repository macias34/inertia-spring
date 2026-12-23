package io.github.macias34.inertia

import tools.jackson.core.type.TypeReference
import tools.jackson.databind.JavaType
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.util.Optional
import kotlin.reflect.typeOf
import kotlin.time.Duration
import kotlin.time.Instant

public class Prop internal constructor(
    internal val source: PropSource,
    internal val aspects: PropAspects = PropAspects(),
    internal val refusal: String? = null,
) {
    public fun rescue(): Prop = withAspects { copy(rescued = true) }

    public fun merge(): Prop = withMerging { copy(isOn = true) }

    public fun prepend(): Prop = withMerging { copy(isOn = true, prepends = true) }

    public fun deepMerge(): Prop = withMerging { copy(isOn = true, isDeep = true) }

    public fun appendAt(path: String): Prop = withMerging { copy(isOn = true, appendsAt = appendsAt + path) }

    public fun prependAt(path: String): Prop = withMerging { copy(isOn = true, prependsAt = prependsAt + path) }

    public fun matchOn(vararg fields: String): Prop = withMerging { copy(matchOn = matchOn + fields) }

    public fun once(): Prop = withOnce { copy(isOn = true) }

    public fun onceKey(key: String): Prop = withOnce { copy(isOn = true, key = key) }

    public fun expiresIn(duration: Duration): Prop {
        val expiryNeverComes = duration.isInfinite()
        return if (expiryNeverComes) {
            refused(
                "its expiry $duration is not a finite duration. " +
                    "Pass a finite duration to expiresIn, or leave expiresIn out so the value never expires.",
            )
        } else {
            withOnce { copy(isOn = true, expiry = OnceExpiry.In(duration)) }
        }
    }

    public fun expiresAt(instant: Instant): Prop = withOnce { copy(isOn = true, expiry = OnceExpiry.At(instant)) }

    public fun fresh(enabled: Boolean = true): Prop = withOnce { copy(isFresh = enabled) }

    internal fun withAspects(change: PropAspects.() -> PropAspects): Prop =
        Prop(source = source, aspects = aspects.change(), refusal = refusal)

    private fun refused(reason: String): Prop = Prop(source = source, aspects = aspects, refusal = refusal ?: reason)

    private fun withMerging(change: Merging.() -> Merging): Prop = withAspects { copy(merging = merging.change()) }

    private fun withOnce(change: Once.() -> Once): Prop = withAspects { copy(once = once.change()) }
}

internal sealed interface PropSource {
    class Nested(val props: Map<String, Prop>) : PropSource

    sealed interface OfAValue : PropSource {
        val type: TypeReference<*>?
    }

    class Eager(override val type: TypeReference<*>?, val encode: (JsonMapper, JavaType?) -> JsonNode) : OfAValue

    class Lazy(override val type: TypeReference<*>?, val load: (JsonMapper, JavaType?) -> JsonNode) : OfAValue
}

internal data class PropAspects(
    val loading: PropLoading = PropLoading.WithThePage,
    val rescued: Boolean = false,
    val merging: Merging = Merging(),
    val scroll: Scroll? = null,
    val once: Once = Once(),
) {
    fun isPlain(): Boolean = loading == PropLoading.WithThePage && !merging.isOn && scroll == null && !once.isOn
}

internal data class Merging(
    val isOn: Boolean = false,
    val isDeep: Boolean = false,
    val prepends: Boolean = false,
    val appendsAt: List<String> = emptyList(),
    val prependsAt: List<String> = emptyList(),
    val matchOn: List<String> = emptyList(),
) {
    fun mergesAtItsRoot(): Boolean = appendsAt.isEmpty() && prependsAt.isEmpty()

    fun prependsAtItsRoot(): Boolean = prepends && mergesAtItsRoot()
}

internal data class Once(
    val isOn: Boolean = false,
    val key: String? = null,
    val expiry: OnceExpiry? = null,
    val isFresh: Boolean = false,
) {
    fun keyAt(path: String): String = key ?: path

    fun letsTheClientKeepIt(): Boolean = isOn && !isFresh
}

internal sealed interface OnceExpiry {
    fun epochMillisecondsFrom(now: Instant): Long

    class In(private val duration: Duration) : OnceExpiry {
        override fun epochMillisecondsFrom(now: Instant): Long =
            now.toEpochMilliseconds() + duration.inWholeMilliseconds
    }

    class At(private val instant: Instant) : OnceExpiry {
        override fun epochMillisecondsFrom(now: Instant): Long = instant.coerceAtLeast(now).toEpochMilliseconds()
    }
}

@PublishedApi
internal sealed interface PropLoading {
    data object WithThePage : PropLoading

    data object Always : PropLoading

    data object Optional : PropLoading

    class Deferred(val group: String) : PropLoading
}

@PublishedApi
internal fun <T> eagerProp(type: TypeReference<T>, value: T, loading: PropLoading = PropLoading.WithThePage): Prop =
    Prop(
        source = PropSource.Eager(
            type = type,
            encode = { jsonMapper, staticType -> jsonMapper.encode(value = value, staticType = staticType) },
        ),
        aspects = PropAspects(loading = loading),
    )

@PublishedApi
internal inline fun <reified T> valueProp(value: T, loading: PropLoading = PropLoading.WithThePage): Prop =
    if (value is Function<*>) {
        propOfAFunctionValue()
    } else {
        eagerProp(type = object : TypeReference<T>() {}, value = value, loading = loading)
    }

@PublishedApi
internal fun propOfAFunctionValue(): Prop {
    val refusal = "its value is a function, which is never serialized. " +
        "Put lazy { } to load it with the page, or put the value it returns."
    return Prop(source = PropSource.Eager(type = null, encode = { _, _ -> error(refusal) }), refusal = refusal)
}

@PublishedApi
internal fun <T> lazyProp(type: TypeReference<T>, value: () -> T, loading: PropLoading): Prop = Prop(
    source = PropSource.Lazy(
        type = type,
        load = { jsonMapper, staticType -> jsonMapper.encode(value = value(), staticType = staticType) },
    ),
    aspects = PropAspects(loading = loading),
)

@PublishedApi
internal inline fun <reified T> lambdaProp(factory: String, noinline value: () -> T, loading: PropLoading): Prop {
    val lambdaReturnsAProp = typeOf<T>().classifier == Prop::class

    return if (lambdaReturnsAProp) {
        propOfALambdaReturningAProp(factory)
    } else {
        lazyProp(type = object : TypeReference<T>() {}, value = value, loading = loading)
    }
}

@PublishedApi
internal fun propOfALambdaReturningAProp(factory: String): Prop {
    val refusal = "the lambda of $factory { } returns a Prop. " +
        "Return a serializable value from it, or put the Prop itself."
    return Prop(source = PropSource.Lazy(type = null, load = { _, _ -> error(refusal) }), refusal = refusal)
}

@PublishedApi
internal fun nestedProp(builder: PropsBuilder): Prop = Prop(PropSource.Nested(builder.props))

internal fun JsonMapper.encode(value: Any?, staticType: JavaType?): JsonNode {
    val staticTypeIsAContainerOrOptional =
        staticType != null && (staticType.isContainerType || staticType.isTypeOrSubTypeOf(Optional::class.java))

    return if (staticTypeIsAContainerOrOptional) writerFor(staticType).valueToTree(value) else valueToTree(value)
}
