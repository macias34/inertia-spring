package io.github.macias34.inertia

import kotlin.time.Clock

internal class PropsMetadata(private val request: PropsRequest, private val clock: Clock) {
    val mergeProps: MutableList<String> = mutableListOf()
    val prependProps: MutableList<String> = mutableListOf()
    val deepMergeProps: MutableList<String> = mutableListOf()
    val matchPropsOn: MutableList<String> = mutableListOf()
    val deferredProps: LinkedHashMap<String, MutableList<String>> = LinkedHashMap()
    val rescuedProps: MutableList<String> = mutableListOf()
    val scrollProps: LinkedHashMap<String, ScrollPropMetadata> = LinkedHashMap()
    val onceProps: LinkedHashMap<String, OncePropMetadata> = LinkedHashMap()

    fun describeLoaded(path: String, aspects: PropAspects) {
        val scroll = aspects.scroll
        val merging = scroll?.let { aspects.merging.withItemsScrolledInto(it.wrapper) } ?: aspects.merging

        describeMerging(path = path, merging = merging)
        scroll?.let { describeScroll(path = path, metadata = it.metadata) }
        describeOnce(path = path, once = aspects.once)
    }

    fun describeLeftOutOfAFullVisit(path: String, aspects: PropAspects) {
        val loading = aspects.loading
        val clientAlreadyLoadedIt = request.clientAlreadyLoaded(path = path, once = aspects.once)
        val isStillToLoadInItsGroup = loading is PropLoading.Deferred && !clientAlreadyLoadedIt
        if (isStillToLoadInItsGroup) {
            deferredProps.getOrPut(key = loading.group) { mutableListOf() } += path
        }

        describeMerging(path = path, merging = aspects.merging)
        describeOnce(path = path, once = aspects.once)
    }

    fun describeAlreadyLoadedByTheClient(path: String, aspects: PropAspects) {
        describeOnce(path = path, once = aspects.once)
    }

    fun describeRescued(path: String) {
        rescuedProps += path
    }

    fun addAll(other: PropsMetadata) {
        mergeProps += other.mergeProps
        prependProps += other.prependProps
        deepMergeProps += other.deepMergeProps
        matchPropsOn += other.matchPropsOn
        other.deferredProps.forEach { (group, paths) ->
            deferredProps.getOrPut(key = group) { mutableListOf() } += paths
        }
        rescuedProps += other.rescuedProps
        scrollProps += other.scrollProps
        onceProps += other.onceProps
    }

    private fun Merging.withItemsScrolledInto(wrapper: String): Merging = if (request.scrollItemsArePrepended) {
        copy(prependsAt = prependsAt + wrapper)
    } else {
        copy(appendsAt = appendsAt + wrapper)
    }

    private fun describeMerging(path: String, merging: Merging) {
        val clientResetsIt = path in request.resetPaths
        if (!merging.isOn || clientResetsIt || reloadLeavesOutTheMetadataOf(path)) return

        when {
            merging.isDeep -> deepMergeProps += path

            merging.prependsAtItsRoot() -> prependProps += path

            merging.mergesAtItsRoot() -> mergeProps += path

            else -> {
                mergeProps += merging.appendsAt.map { "$path.$it" }
                prependProps += merging.prependsAt.map { "$path.$it" }
            }
        }
        matchPropsOn += merging.matchOn.map { "$path.$it" }
    }

    private fun describeScroll(path: String, metadata: ScrollMetadata) {
        scrollProps[path] = ScrollPropMetadata(
            pageName = metadata.pageName,
            previousPage = metadata.previousPage,
            nextPage = metadata.nextPage,
            currentPage = metadata.currentPage,
            reset = path in request.resetPaths,
        )
    }

    private fun describeOnce(path: String, once: Once) {
        if (!once.isOn || reloadLeavesOutTheMetadataOf(path)) return

        onceProps[once.keyAt(path)] = OncePropMetadata(
            prop = path,
            expiresAt = once.expiry?.epochMillisecondsFrom(clock.now()),
        )
    }

    private fun reloadLeavesOutTheMetadataOf(path: String): Boolean {
        val reload = request.partialReload
        return reload != null && !reload.describes(path)
    }
}
