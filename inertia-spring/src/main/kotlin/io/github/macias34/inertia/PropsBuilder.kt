package io.github.macias34.inertia

public class PropsBuilder @PublishedApi internal constructor() {
    internal val props: LinkedHashMap<String, Prop> = LinkedHashMap()

    public fun put(key: String, value: Prop) {
        val refusal = value.refusal
        require(refusal == null) { "The Inertia prop $key cannot be put: $refusal" }

        props[key] = value
    }

    public inline fun <reified T> put(key: String, value: T) {
        put(key = key, value = valueProp(value))
    }

    public inline fun <reified T> lazy(noinline value: () -> T): Prop =
        lambdaProp(factory = "lazy", value = value, loading = PropLoading.WithThePage)

    public inline fun <reified T> optional(noinline value: () -> T): Prop =
        lambdaProp(factory = "optional", value = value, loading = PropLoading.Optional)

    public fun always(value: Prop): Prop = value.withAspects { copy(loading = PropLoading.Always) }

    public inline fun <reified T> always(value: T): Prop = valueProp(value = value, loading = PropLoading.Always)

    public inline fun <reified T> always(noinline value: () -> T): Prop =
        lambdaProp(factory = "always", value = value, loading = PropLoading.Always)

    public inline fun <reified T> deferred(group: String = "default", noinline value: () -> T): Prop =
        lambdaProp(factory = "deferred", value = value, loading = PropLoading.Deferred(group))

    public fun merge(value: Prop): Prop = value.merge()

    public inline fun <reified T> merge(value: T): Prop = valueProp(value).merge()

    public inline fun <reified T> merge(noinline value: () -> T): Prop =
        lambdaProp(factory = "merge", value = value, loading = PropLoading.WithThePage).merge()

    public fun deepMerge(value: Prop): Prop = value.deepMerge()

    public inline fun <reified T> deepMerge(value: T): Prop = valueProp(value).deepMerge()

    public inline fun <reified T> deepMerge(noinline value: () -> T): Prop =
        lambdaProp(factory = "deepMerge", value = value, loading = PropLoading.WithThePage).deepMerge()

    public fun scroll(value: Prop, metadata: ScrollMetadata, wrapper: String = "data"): Prop = value.withAspects {
        copy(merging = merging.copy(isOn = true), scroll = Scroll(metadata = metadata, wrapper = wrapper))
    }

    public inline fun <reified T> scroll(value: T, metadata: ScrollMetadata, wrapper: String = "data"): Prop =
        scroll(value = valueProp(value), metadata = metadata, wrapper = wrapper)

    public inline fun <reified T> scroll(
        noinline value: () -> T,
        metadata: ScrollMetadata,
        wrapper: String = "data",
    ): Prop = scroll(
        value = lambdaProp(factory = "scroll", value = value, loading = PropLoading.WithThePage),
        metadata = metadata,
        wrapper = wrapper,
    )

    public inline fun <reified T> once(noinline value: () -> T): Prop =
        lambdaProp(factory = "once", value = value, loading = PropLoading.WithThePage).once()

    public inline fun props(block: PropsBuilder.() -> Unit): Prop = nestedProp(PropsBuilder().apply(block))
}
