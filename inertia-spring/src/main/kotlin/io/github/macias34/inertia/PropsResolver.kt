package io.github.macias34.inertia

import org.apache.commons.logging.Log
import org.apache.commons.logging.LogFactory
import tools.jackson.databind.JavaType
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ArrayNode
import tools.jackson.databind.node.ObjectNode
import tools.jackson.databind.type.TypeFactory
import kotlin.time.Clock

internal class ResolvedProps(val props: ObjectNode, val sharedProps: List<String>, val metadata: PropsMetadata)

internal class PropsResolver(
    private val jsonMapper: JsonMapper,
    private val request: PropsRequest,
    private val clock: Clock,
) {
    private var collected = PropsMetadata(request = request, clock = clock)
    private val typeOfAJsonValue: JavaType = jsonMapper.typeFactory.constructType(JsonNode::class.java)

    fun resolve(
        sharedByApp: Map<String, Prop>,
        sharedByCall: List<Pair<String, Prop>>,
        props: Map<String, Prop>,
    ): ResolvedProps {
        val typeFactory = jsonMapper.typeFactory
        val shared = sharedByApp.toNodes(typeFactory)
        sharedByCall.forEach { (key, prop) -> shared.set(dottedKey = key, node = prop.toNode(typeFactory)) }
        val sharedPropKeys = shared.keys.map { it.substringBefore('.') }.distinct()

        val page = LinkedHashMap(shared)
        props.forEach { (key, prop) -> page[key] = prop.toNode(typeFactory) }
        page.unpackDottedKeys()

        val resolvedProps = objectNodeOf(page.resolveEach(parentPath = null, parentIsSentWhole = false))

        return ResolvedProps(props = resolvedProps, sharedProps = sharedPropKeys, metadata = collected)
    }

    private fun PropNodes.resolveEach(parentPath: String?, parentIsSentWhole: Boolean): Map<String, JsonNode> =
        buildMap {
            this@resolveEach.forEach { (key, node) ->
                val path = parentPath?.let { "$it.$key" } ?: key
                node.resolveAt(path = path, parentIsSentWhole = parentIsSentWhole)?.let { put(key = key, value = it) }
            }
        }

    private fun PropNode.resolveAt(path: String, parentIsSentWhole: Boolean): JsonNode? {
        val reload = request.partialReload
            ?: return resolveOnFullVisit(path = path, parentIsSentWhole = parentIsSentWhole)
        val reloadWantsIt = aspects.loading == PropLoading.Always || parentIsSentWhole || reload.wants(path)

        return if (reloadWantsIt) load(path = path, parentIsSentWhole = parentIsSentWhole) else null
    }

    private fun PropNode.resolveOnFullVisit(path: String, parentIsSentWhole: Boolean): JsonNode? =
        when (aspects.loading) {
            PropLoading.WithThePage, PropLoading.Always ->
                loadUnlessTheClientAlreadyHoldsIt(path = path, parentIsSentWhole = parentIsSentWhole)

            PropLoading.Optional, is PropLoading.Deferred -> {
                collected.describeLeftOutOfAFullVisit(path = path, aspects = aspects)
                null
            }
        }

    private fun PropNode.loadUnlessTheClientAlreadyHoldsIt(path: String, parentIsSentWhole: Boolean): JsonNode? {
        val clientAlreadyHoldsIt = request.isInertia && request.clientAlreadyLoaded(path = path, once = aspects.once)
        if (clientAlreadyHoldsIt) {
            collected.describeAlreadyLoadedByTheClient(path = path, aspects = aspects)
            return null
        }

        return load(path = path, parentIsSentWhole = parentIsSentWhole)
    }

    private fun PropNode.load(path: String, parentIsSentWhole: Boolean): JsonNode? {
        val isSentWhole = parentIsSentWhole || !isFilteredInside()

        return leftOutIfItFailsWhenRescued(path) {
            when (this) {
                is PropNode.Branch -> {
                    collected.describeLoaded(path = path, aspects = aspects)
                    resolve(path = path, isSentWhole = isSentWhole)
                }

                is PropNode.Leaf -> loadWithWhatIsInside(path = path, isSentWhole = isSentWhole)
            }
        }
    }

    private fun PropNode.leftOutIfItFailsWhenRescued(path: String, loadIt: () -> JsonNode): JsonNode? {
        if (!aspects.rescued) return loadIt()

        val collectedOutside = collected
        collected = PropsMetadata(request = request, clock = clock)
        val loaded = runCatching { loadIt() }
        val collectedInside = collected
        collected = collectedOutside

        return loaded.fold(
            onSuccess = { value ->
                collected.addAll(collectedInside)
                value
            },
            onFailure = { failure ->
                if (failure is InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw failure
                }

                log.error("Inertia rescued the prop $path", failure)
                collected.describeRescued(path)
                null
            },
        )
    }

    private fun PropNode.Branch.resolve(path: String, isSentWhole: Boolean): JsonNode {
        val resolved = children.resolveEach(parentPath = path, parentIsSentWhole = isSentWhole)
        val itemsAreStillInOrder = resolved.keys.withIndex().all { (index, key) -> key == index.toString() }
        val staysAList = holdsListItems && itemsAreStillInOrder

        return if (staysAList) arrayNodeOf(resolved.values) else objectNodeOf(resolved)
    }

    private fun PropNode.Leaf.loadWithWhatIsInside(path: String, isSentWhole: Boolean): JsonNode {
        val value = when (source) {
            is PropSource.Eager -> source.encode(jsonMapper, type)
            is PropSource.Lazy -> source.load(jsonMapper, type)
        }
        collected.describeLoaded(path = path, aspects = aspects)

        val reload = request.partialReload
        val reloadMayLeaveOutSomethingInside =
            reload != null && !isSentWhole && value.isContainer && reload.mayLeaveOutSomethingInside(path)
        val needsResolvingInside = dottedChildren.isNotEmpty() || reloadMayLeaveOutSomethingInside

        return if (needsResolvingInside) {
            branchWithDottedChildren(value = value, typeOfItems = typeOfItemsIn(type))
                .resolve(path = path, isSentWhole = isSentWhole)
        } else {
            value
        }
    }

    private fun typeOfItemsIn(type: JavaType?): JavaType? = when {
        type == null -> null
        type.isOfAJsonValue() -> typeOfAJsonValue
        type.holdsItems() -> type.contentType
        else -> null
    }
}

private val log: Log = LogFactory.getLog(PropsResolver::class.java)

private typealias PropNodes = LinkedHashMap<String, PropNode>

private sealed interface PropNode {
    val aspects: PropAspects

    fun isFilteredInside(): Boolean

    class Leaf(
        val source: PropSource.OfAValue,
        val type: JavaType?,
        override val aspects: PropAspects,
        val dottedChildren: List<DottedChild> = emptyList(),
    ) : PropNode {
        override fun isFilteredInside(): Boolean {
            val holdsAPlainValue = source is PropSource.Eager && type.isOfAPlainValue()
            val wasUnpackedIntoLikeAPlainValue = dottedChildren.isNotEmpty()

            return aspects.isPlain() && (holdsAPlainValue || wasUnpackedIntoLikeAPlainValue)
        }

        fun withDottedChild(segments: List<String>, node: PropNode): Leaf = Leaf(
            source = source,
            type = type,
            aspects = aspects,
            dottedChildren = dottedChildren + DottedChild(segments = segments, node = node),
        )

        fun branchWithDottedChildren(value: JsonNode, typeOfItems: JavaType?): Branch {
            val branch = value.toBranch(typeOfItems)
            dottedChildren.forEach { child -> branch.children.set(segments = child.segments, node = child.node) }
            return branch
        }
    }

    class Branch(
        val children: PropNodes,
        override val aspects: PropAspects = PropAspects(),
        val holdsListItems: Boolean = false,
    ) : PropNode {
        override fun isFilteredInside(): Boolean = aspects.isPlain()
    }
}

private class DottedChild(val segments: List<String>, val node: PropNode)

private fun PropNodes.unpackDottedKeys() {
    keys.filter { '.' in it }.forEach { dottedKey ->
        val node = getValue(dottedKey)
        remove(dottedKey)
        set(dottedKey = dottedKey, node = node)
    }
}

private fun PropNodes.set(dottedKey: String, node: PropNode) {
    set(segments = dottedKey.split('.'), node = node)
}

private fun PropNodes.set(segments: List<String>, node: PropNode) {
    val key = segments.first()
    val segmentsBelow = segments.drop(1)
    if (segmentsBelow.isEmpty()) {
        this[key] = node
        return
    }

    this[key] = when (val existing = this[key]) {
        is PropNode.Branch -> existing.also { it.children.set(segments = segmentsBelow, node = node) }
        is PropNode.Leaf -> existing.withDottedChild(segments = segmentsBelow, node = node)
        null -> PropNode.Branch(PropNodes()).also { it.children.set(segments = segmentsBelow, node = node) }
    }
}

private fun JavaType.isOfAJsonValue(): Boolean = isTypeOrSubTypeOf(JsonNode::class.java)

private fun JavaType.holdsItems(): Boolean = isMapLikeType || isCollectionLikeType || isArrayType

private fun JavaType?.isOfAPlainValue(): Boolean {
    if (this == null) return false

    return holdsItems() || isOfAJsonValue()
}

private fun JsonNode.toBranch(typeOfItems: JavaType?): PropNode.Branch = when (this) {
    is ObjectNode -> PropNode.Branch(
        children = properties().associateTo(PropNodes()) { (key, value) -> key to value.toLeaf(typeOfItems) },
    )

    is ArrayNode -> PropNode.Branch(
        children = withIndex().associateTo(PropNodes()) { (index, value) ->
            index.toString() to value.toLeaf(typeOfItems)
        },
        holdsListItems = true,
    )

    else -> PropNode.Branch(PropNodes())
}

private fun JsonNode.toLeaf(type: JavaType?): PropNode = PropNode.Leaf(
    source = PropSource.Eager(type = null, encode = { _, _ -> this }),
    type = type,
    aspects = PropAspects(),
)

private fun Prop.toNode(typeFactory: TypeFactory): PropNode = when (val source = source) {
    is PropSource.Nested -> PropNode.Branch(children = source.props.toNodes(typeFactory), aspects = aspects)

    is PropSource.OfAValue -> PropNode.Leaf(
        source = source,
        type = source.type?.let { typeFactory.constructType(it) },
        aspects = aspects,
    )
}

private fun Map<String, Prop>.toNodes(typeFactory: TypeFactory): PropNodes =
    mapValuesTo(PropNodes()) { (_, prop) -> prop.toNode(typeFactory) }
