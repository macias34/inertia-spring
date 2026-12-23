package io.github.macias34.inertia

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.web.servlet.DispatcherServlet
import org.springframework.web.servlet.FlashMap
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.support.RequestContextUtils
import tools.jackson.core.type.TypeReference
import tools.jackson.databind.node.JsonNodeFactory
import tools.jackson.databind.node.ObjectNode

internal object FlashKey {
    const val FLASH_DATA = "inertia.flash_data"
    const val CLEAR_HISTORY = "inertia.clear_history"
    const val PRESERVE_FRAGMENT = "inertia.preserve_fragment"
    const val ERRORS = "errors"
}

internal class TakenFlash(val data: ObjectNode, val clearsHistory: Boolean, val preservesFragment: Boolean)

public inline fun <reified T> HttpServletRequest.inertiaFlash(key: String, value: T) {
    flash(key = key, type = object : TypeReference<T>() {}, value = value)
}

public inline fun <reified T> ServerRequest.inertiaFlash(key: String, value: T) {
    servletRequest().inertiaFlash(key = key, value = value)
}

@PublishedApi
internal fun <T> HttpServletRequest.flash(key: String, type: TypeReference<T>, value: T) {
    val jsonMapper = inertiaConfig.jsonMapper
    val encoded = jsonMapper.encode(value = value, staticType = jsonMapper.typeFactory.constructType(type))
    val pending = pendingFlash()

    pending.putFlashData(pending.flashData().set(key, encoded))
}

public fun HttpServletRequest.inertiaForgetFlashed(vararg keys: String) {
    val pending = pendingFlash()

    pending.putFlashData(pending.flashData().withoutKeysOrPaths(keys.toList()))
}

public fun ServerRequest.inertiaForgetFlashed(vararg keys: String) {
    servletRequest().inertiaForgetFlashed(*keys)
}

public fun HttpServletRequest.inertiaClearHistory() {
    pendingFlash()[FlashKey.CLEAR_HISTORY] = FLAG_IS_SET
}

public fun ServerRequest.inertiaClearHistory() {
    servletRequest().inertiaClearHistory()
}

public fun HttpServletRequest.inertiaPreserveFragment() {
    pendingFlash()[FlashKey.PRESERVE_FRAGMENT] = FLAG_IS_SET
}

public fun ServerRequest.inertiaPreserveFragment() {
    servletRequest().inertiaPreserveFragment()
}

internal fun HttpServletRequest.takeFlash(): TakenFlash {
    val pending = pendingFlash()
    val data = pending.flashData()
    pending.remove(FlashKey.FLASH_DATA)

    return TakenFlash(
        data = data,
        clearsHistory = pending.remove(FlashKey.CLEAR_HISTORY) == FLAG_IS_SET,
        preservesFragment = pending.remove(FlashKey.PRESERVE_FRAGMENT) == FLAG_IS_SET,
    )
}

internal fun HttpServletRequest.pendingFlash(): FlashMap {
    val output = outputFlashMap() ?: error(OUTSIDE_DISPATCHER_SERVLET)
    val flashMapCarriedInto = getAttribute(CARRIED_INTO_ATTRIBUTE)
    val outputIsCarried = flashMapCarriedInto === output

    if (!outputIsCarried) {
        val flashedEarlier = flashMapCarriedInto as? FlashMap ?: RequestContextUtils.getInputFlashMap(this).orEmpty()
        keysThatTravelOn.forEach { key -> flashedEarlier[key]?.let { value -> output.putIfAbsent(key, value) } }
        setAttribute(CARRIED_INTO_ATTRIBUTE, output)
    }

    return output
}

internal fun HttpServletRequest.saveFlashFor(location: String, response: HttpServletResponse) {
    if (outputFlashMap() == null) return

    val springSavedItAlready = pendingFlash().expirationTime != EXPIRATION_NOT_STARTED
    if (!springSavedItAlready) RequestContextUtils.saveOutputFlashMap(location, this, response)
}

private fun HttpServletRequest.outputFlashMap(): FlashMap? =
    getAttribute(DispatcherServlet.OUTPUT_FLASH_MAP_ATTRIBUTE) as? FlashMap

internal fun FlashMap.flashData(): ObjectNode {
    val text = this[FlashKey.FLASH_DATA] as? String ?: return JsonNodeFactory.instance.objectNode()
    return plainJsonMapper.readTree(text) as ObjectNode
}

internal fun FlashMap.putFlashData(data: ObjectNode) {
    if (data.isEmpty) {
        remove(FlashKey.FLASH_DATA)
    } else {
        this[FlashKey.FLASH_DATA] = plainJsonMapper.writeValueAsString(data)
    }
}

private fun ObjectNode.withoutKeysOrPaths(keys: List<String>): ObjectNode =
    keys.fold(this) { flashed, key -> flashed.withoutKeyOrPath(key) }

private fun ObjectNode.withoutKeyOrPath(key: String): ObjectNode =
    if (has(key)) deepCopy().apply { remove(key) } else withoutPath(key.split('.'))

private fun ObjectNode.withoutPath(segments: List<String>): ObjectNode {
    val key = segments.first()
    val segmentsBelow = segments.drop(1)
    val holder = get(key) as? ObjectNode

    return when {
        segmentsBelow.isEmpty() -> deepCopy().apply { remove(key) }
        holder == null -> this
        else -> deepCopy().set(key, holder.withoutPath(segmentsBelow))
    }
}

private val keysThatTravelOn = setOf(FlashKey.FLASH_DATA, FlashKey.CLEAR_HISTORY, FlashKey.PRESERVE_FRAGMENT)

private const val FLAG_IS_SET = "true"

private const val EXPIRATION_NOT_STARTED = -1L

private const val OUTSIDE_DISPATCHER_SERVLET =
    "inertia-spring flashes through Spring MVC's FlashMap: call it from a handler that DispatcherServlet runs"

private const val CARRIED_INTO_ATTRIBUTE = "io.github.macias34.inertia.FlashMaps.carriedInto"
