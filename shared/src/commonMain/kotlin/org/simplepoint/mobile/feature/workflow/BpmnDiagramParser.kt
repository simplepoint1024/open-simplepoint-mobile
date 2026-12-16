package org.simplepoint.mobile.feature.workflow

import kotlin.math.max
import kotlin.math.min

enum class BpmnNodeKind {
    START_EVENT,
    END_EVENT,
    USER_TASK,
    SERVICE_TASK,
    GATEWAY_EXCLUSIVE,
    GATEWAY_PARALLEL,
    GATEWAY_INCLUSIVE,
    SUB_PROCESS,
    OTHER
}

data class BpmnPoint(
    val x: Float,
    val y: Float
)

data class BpmnNode(
    val id: String,
    val name: String,
    val kind: BpmnNodeKind,
    val rawType: String,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val status: String = "PENDING"
) {
    val centerX: Float get() = x + width / 2f
    val centerY: Float get() = y + height / 2f
}

data class BpmnEdge(
    val id: String,
    val sourceRef: String,
    val targetRef: String,
    val name: String? = null,
    val waypoints: List<BpmnPoint> = emptyList(),
    val traversed: Boolean = false
)

data class ParsedBpmnDiagram(
    val nodes: List<BpmnNode>,
    val edges: List<BpmnEdge>,
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float
) {
    val contentWidth: Float get() = max(1f, maxX - minX)
    val contentHeight: Float get() = max(1f, maxY - minY)
}

/**
 * Pure-Kotlin Multiplatform BPMN 2.0 XML parser supporting both bpmn-js (`dc:`/`di:`) and Flowable
 * (`omgdc:`/`omgdi:`) diagram interchange tags, plus automatic topological layout fallback and
 * PC-parity status aggregation (`ACTIVE` > `REJECTED`/`FAILED` > `CANCELED`/`WITHDRAWN` > `COMPLETED` > `PENDING`).
 */
object BpmnDiagramParser {

    private val STATUS_PRIORITY = mapOf(
        "COMPLETED" to 1,
        "CANCELED" to 2,
        "CANCELLED" to 2,
        "WITHDRAWN" to 2,
        "REJECTED" to 3,
        "FAILED" to 3,
        "ACTIVE" to 4
    )

    private val NODE_TAG_REGEX = Regex(
        """<(?:[A-Za-z0-9_-]+:)?(startEvent|endEvent|intermediateThrowEvent|intermediateCatchEvent|boundaryEvent|userTask|serviceTask|scriptTask|receiveTask|manualTask|businessRuleTask|sendTask|callActivity|subProcess|task|exclusiveGateway|parallelGateway|inclusiveGateway|eventBasedGateway)\b([^>]*?)/?>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val FLOW_TAG_REGEX = Regex(
        """<(?:[A-Za-z0-9_-]+:)?sequenceFlow\b([^>]*?)/?>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val SHAPE_BLOCK_REGEX = Regex(
        """<(?:[A-Za-z0-9_-]+:)?BPMNShape\b([^>]*?)>(.*?)</(?:[A-Za-z0-9_-]+:)?BPMNShape>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val BOUNDS_TAG_REGEX = Regex(
        """<(?:[A-Za-z0-9_-]+:)?Bounds\b([^>]*?)/?>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val EDGE_BLOCK_REGEX = Regex(
        """<(?:[A-Za-z0-9_-]+:)?BPMNEdge\b([^>]*?)>(.*?)</(?:[A-Za-z0-9_-]+:)?BPMNEdge>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val WAYPOINT_TAG_REGEX = Regex(
        """<(?:[A-Za-z0-9_-]+:)?waypoint\b([^>]*?)/?>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val ATTR_REGEX = Regex("""([A-Za-z0-9_:-]+)\s*=\s*(?:"([^"]*)"|'([^']*)')""")

    /** Aggregates per-activity statuses matching PC Web `ProcessStatusDiagram/state.ts`. */
    fun aggregateStatuses(
        activities: List<WorkflowActivityState>,
        activeActivityIds: List<String>
    ): Map<String, String> {
        val result = linkedMapOf<String, String>()
        for (act in activities) {
            val status = act.status.trim().uppercase()
            val cur = result[act.activityId]
            if (cur == null || (STATUS_PRIORITY[status] ?: 0) >= (STATUS_PRIORITY[cur] ?: 0)) {
                result[act.activityId] = status
            }
        }
        activeActivityIds.forEach { id ->
            if (id.isNotBlank()) result[id] = "ACTIVE"
        }
        return result
    }

    fun parse(
        bpmnXml: String?,
        activities: List<WorkflowActivityState> = emptyList(),
        activeActivityIds: List<String> = emptyList()
    ): ParsedBpmnDiagram? {
        val statuses = aggregateStatuses(activities, activeActivityIds)
        val activityNamesById = activities
            .filter { !it.activityName.isNullOrBlank() }
            .associate { it.activityId to it.activityName!!.trim() }

        val xml = bpmnXml?.trim().orEmpty()
        if (xml.isEmpty()) {
            return buildFromActivitiesFallback(activities, statuses)
        }

        // 1. Parse visual bounds from <bpmndi:BPMNShape>
        val boundsByElement = linkedMapOf<String, FloatArray>()
        SHAPE_BLOCK_REGEX.findAll(xml).forEach { match ->
            val shapeAttrs = parseAttributes(match.groupValues[1])
            val elementId = shapeAttrs["bpmnElement"]?.takeIf { it.isNotBlank() } ?: return@forEach
            val boundsMatch = BOUNDS_TAG_REGEX.find(match.groupValues[2]) ?: return@forEach
            val bAttrs = parseAttributes(boundsMatch.groupValues[1])
            val x = bAttrs["x"]?.toFloatOrNull() ?: return@forEach
            val y = bAttrs["y"]?.toFloatOrNull() ?: return@forEach
            val w = bAttrs["width"]?.toFloatOrNull() ?: return@forEach
            val h = bAttrs["height"]?.toFloatOrNull() ?: return@forEach
            boundsByElement[elementId] = floatArrayOf(x, y, w, h)
        }

        // 2. Parse visual edge waypoints from <bpmndi:BPMNEdge>
        val waypointsByFlow = linkedMapOf<String, List<BpmnPoint>>()
        EDGE_BLOCK_REGEX.findAll(xml).forEach { match ->
            val edgeAttrs = parseAttributes(match.groupValues[1])
            val flowId = edgeAttrs["bpmnElement"]?.takeIf { it.isNotBlank() } ?: return@forEach
            val pts = WAYPOINT_TAG_REGEX.findAll(match.groupValues[2]).mapNotNull { wp ->
                val wAttrs = parseAttributes(wp.groupValues[1])
                val x = wAttrs["x"]?.toFloatOrNull() ?: return@mapNotNull null
                val y = wAttrs["y"]?.toFloatOrNull() ?: return@mapNotNull null
                BpmnPoint(x, y)
            }.toList()
            if (pts.size >= 2) {
                waypointsByFlow[flowId] = pts
            }
        }

        // 3. Parse process nodes
        data class RawNode(val id: String, val name: String, val kind: BpmnNodeKind, val rawType: String)
        val rawNodes = mutableListOf<RawNode>()
        val seenNodeIds = linkedSetOf<String>()
        NODE_TAG_REGEX.findAll(xml).forEach { match ->
            val rawTag = match.groupValues[1]
            val attrs = parseAttributes(match.groupValues[2])
            val id = attrs["id"]?.takeIf { it.isNotBlank() } ?: return@forEach
            if (!seenNodeIds.add(id)) return@forEach
            val kind = classifyTag(rawTag)
            val parsedName = attrs["name"]?.trim()?.takeIf { it.isNotEmpty() }
                ?: activityNamesById[id]
                ?: defaultNodeLabel(kind, id)
            rawNodes.add(RawNode(id = id, name = parsedName, kind = kind, rawType = rawTag))
        }

        if (rawNodes.isEmpty()) {
            return buildFromActivitiesFallback(activities, statuses)
        }

        // 4. Parse sequence flows
        data class RawEdge(val id: String, val sourceRef: String, val targetRef: String, val name: String?)
        val rawEdges = mutableListOf<RawEdge>()
        FLOW_TAG_REGEX.findAll(xml).forEach { match ->
            val attrs = parseAttributes(match.groupValues[1])
            val id = attrs["id"]?.takeIf { it.isNotBlank() } ?: "flow-${rawEdges.size}"
            val src = attrs["sourceRef"]?.takeIf { it.isNotBlank() } ?: return@forEach
            val dst = attrs["targetRef"]?.takeIf { it.isNotBlank() } ?: return@forEach
            val name = attrs["name"]?.trim()?.takeIf { it.isNotEmpty() }
            rawEdges.add(RawEdge(id = id, sourceRef = src, targetRef = dst, name = name))
        }

        // 5. Assign coordinates (use BPMNShape bounds if present, else topological auto-layout)
        val hasBounds = rawNodes.any { it.id in boundsByElement }
        val autoPositions = if (!hasBounds) {
            computeTopologicalLayout(rawNodes.map { it.id to it.kind }, rawEdges.map { it.sourceRef to it.targetRef })
        } else {
            emptyMap()
        }

        val nodes = rawNodes.mapIndexed { idx, rn ->
            val b = boundsByElement[rn.id]
            val defaultSize = defaultSizeFor(rn.kind)
            val x: Float
            val y: Float
            val w: Float
            val h: Float
            if (b != null) {
                x = b[0]
                y = b[1]
                w = b[2].coerceAtLeast(24f)
                h = b[3].coerceAtLeast(24f)
            } else {
                val auto = autoPositions[rn.id]
                x = auto?.first ?: (idx * 170f)
                y = auto?.second ?: 60f
                w = defaultSize.first
                h = defaultSize.second
            }
            BpmnNode(
                id = rn.id,
                name = rn.name,
                kind = rn.kind,
                rawType = rn.rawType,
                x = x,
                y = y,
                width = w,
                height = h,
                status = statuses[rn.id] ?: "PENDING"
            )
        }
        val nodesById = nodes.associateBy { it.id }

        val edges = rawEdges.mapNotNull { re ->
            val srcNode = nodesById[re.sourceRef]
            val dstNode = nodesById[re.targetRef]
            val pts = waypointsByFlow[re.id] ?: if (srcNode != null && dstNode != null) {
                listOf(
                    BpmnPoint(srcNode.x + srcNode.width, srcNode.centerY),
                    BpmnPoint(dstNode.x, dstNode.centerY)
                )
            } else null
            if (pts == null || pts.size < 2) return@mapNotNull null
            val srcReached = srcNode != null && srcNode.status != "PENDING"
            val dstReached = dstNode != null && dstNode.status != "PENDING"
            BpmnEdge(
                id = re.id,
                sourceRef = re.sourceRef,
                targetRef = re.targetRef,
                name = re.name,
                waypoints = pts,
                traversed = srcReached && dstReached
            )
        }

        return packDiagram(nodes, edges)
    }

    private fun buildFromActivitiesFallback(
        activities: List<WorkflowActivityState>,
        statuses: Map<String, String>
    ): ParsedBpmnDiagram? {
        if (activities.isEmpty()) return null
        val distinct = activities.distinctBy { it.activityId }
        val nodes = distinct.mapIndexed { idx, act ->
            val kind = classifyTag(act.activityType.orEmpty())
            val (w, h) = defaultSizeFor(kind)
            val x = idx * 170f
            val y = 80f - h / 2f
            BpmnNode(
                id = act.activityId,
                name = act.activityName?.takeIf { it.isNotBlank() } ?: defaultNodeLabel(kind, act.activityId),
                kind = kind,
                rawType = act.activityType ?: "userTask",
                x = x,
                y = y,
                width = w,
                height = h,
                status = statuses[act.activityId] ?: act.status.uppercase()
            )
        }
        val edges = (0 until nodes.lastIndex).map { i ->
            val src = nodes[i]
            val dst = nodes[i + 1]
            BpmnEdge(
                id = "auto-flow-$i",
                sourceRef = src.id,
                targetRef = dst.id,
                waypoints = listOf(
                    BpmnPoint(src.x + src.width, src.centerY),
                    BpmnPoint(dst.x, dst.centerY)
                ),
                traversed = src.status != "PENDING" && dst.status != "PENDING"
            )
        }
        return packDiagram(nodes, edges)
    }

    private fun packDiagram(nodes: List<BpmnNode>, edges: List<BpmnEdge>): ParsedBpmnDiagram {
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        nodes.forEach { n ->
            minX = min(minX, n.x)
            minY = min(minY, n.y)
            maxX = max(maxX, n.x + n.width)
            maxY = max(maxY, n.y + n.height + 24f) // extra space for labels below events/gateways
        }
        edges.forEach { e ->
            e.waypoints.forEach { p ->
                minX = min(minX, p.x)
                minY = min(minY, p.y)
                maxX = max(maxX, p.x)
                maxY = max(maxY, p.y)
            }
        }
        if (!minX.isFinite()) {
            minX = 0f; minY = 0f; maxX = 400f; maxY = 200f
        }
        val pad = 32f
        return ParsedBpmnDiagram(
            nodes = nodes,
            edges = edges,
            minX = minX - pad,
            minY = minY - pad,
            maxX = maxX + pad,
            maxY = maxY + pad
        )
    }

    private fun computeTopologicalLayout(
        nodes: List<Pair<String, BpmnNodeKind>>,
        edges: List<Pair<String, String>>
    ): Map<String, Pair<Float, Float>> {
        val outgoing = linkedMapOf<String, MutableList<String>>()
        val inDegree = linkedMapOf<String, Int>()
        nodes.forEach { (id, _) -> inDegree[id] = 0 }
        edges.forEach { (s, t) ->
            if (s in inDegree && t in inDegree) {
                outgoing.getOrPut(s) { mutableListOf() }.add(t)
                inDegree[t] = (inDegree[t] ?: 0) + 1
            }
        }
        val layerById = linkedMapOf<String, Int>()
        val queue = ArrayDeque<String>()
        inDegree.filterValues { it == 0 }.keys.forEach {
            layerById[it] = 0
            queue.add(it)
        }
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            val curLayer = layerById[cur] ?: 0
            outgoing[cur].orEmpty().forEach { next ->
                val candidate = curLayer + 1
                if ((layerById[next] ?: -1) < candidate) {
                    layerById[next] = candidate
                    queue.add(next)
                }
            }
        }
        nodes.forEachIndexed { idx, (id, _) ->
            if (id !in layerById) layerById[id] = idx
        }
        val byLayer = nodes.groupBy { layerById[it.first] ?: 0 }
        val result = linkedMapOf<String, Pair<Float, Float>>()
        byLayer.toList().sortedBy { it.first }.forEach { (layer, group) ->
            val x = layer * 170f
            group.forEachIndexed { rowIdx, (id, kind) ->
                val (_, h) = defaultSizeFor(kind)
                val centerY = 80f + rowIdx * 120f
                result[id] = x to (centerY - h / 2f)
            }
        }
        return result
    }

    private fun classifyTag(rawTag: String): BpmnNodeKind = when (rawTag.lowercase()) {
        "startevent" -> BpmnNodeKind.START_EVENT
        "endevent" -> BpmnNodeKind.END_EVENT
        "usertask", "manualtask", "task" -> BpmnNodeKind.USER_TASK
        "servicetask", "scripttask", "receivetask", "businessruletask", "sendtask", "callactivity" -> BpmnNodeKind.SERVICE_TASK
        "exclusivegateway", "eventbasedgateway" -> BpmnNodeKind.GATEWAY_EXCLUSIVE
        "parallelgateway" -> BpmnNodeKind.GATEWAY_PARALLEL
        "inclusivegateway" -> BpmnNodeKind.GATEWAY_INCLUSIVE
        "subprocess" -> BpmnNodeKind.SUB_PROCESS
        else -> BpmnNodeKind.OTHER
    }

    private fun defaultSizeFor(kind: BpmnNodeKind): Pair<Float, Float> = when (kind) {
        BpmnNodeKind.START_EVENT, BpmnNodeKind.END_EVENT -> 40f to 40f
        BpmnNodeKind.GATEWAY_EXCLUSIVE, BpmnNodeKind.GATEWAY_PARALLEL, BpmnNodeKind.GATEWAY_INCLUSIVE -> 50f to 50f
        BpmnNodeKind.SUB_PROCESS -> 140f to 90f
        else -> 116f to 64f
    }

    private fun defaultNodeLabel(kind: BpmnNodeKind, id: String): String = when (kind) {
        BpmnNodeKind.START_EVENT -> "开始"
        BpmnNodeKind.END_EVENT -> "结束"
        BpmnNodeKind.GATEWAY_EXCLUSIVE -> "条件判断"
        BpmnNodeKind.GATEWAY_PARALLEL -> "并行分支"
        BpmnNodeKind.GATEWAY_INCLUSIVE -> "包容分支"
        else -> id
    }

    private fun parseAttributes(raw: String): Map<String, String> {
        val out = linkedMapOf<String, String>()
        ATTR_REGEX.findAll(raw).forEach { m ->
            val key = m.groupValues[1].substringAfter(':')
            val value = unescapeXml(m.groupValues[2].ifEmpty { m.groupValues[3] })
            out[key] = value
        }
        return out
    }

    private fun unescapeXml(input: String): String {
        if (!input.contains('&')) return input
        return input
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")
            .replace("&#10;", "\n")
            .replace("&#13;", "")
    }
}
