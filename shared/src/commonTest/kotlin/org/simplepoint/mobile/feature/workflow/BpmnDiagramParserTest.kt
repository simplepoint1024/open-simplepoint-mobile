package org.simplepoint.mobile.feature.workflow

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BpmnDiagramParserTest {

    @Test
    fun parsesStandardBpmnXmlWithCoordinatesAndAppliesStatusPriority() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                              xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
                              xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
                              xmlns:di="http://www.omg.org/spec/DD/20100524/DI">
              <bpmn:process id="proc1" isExecutable="true">
                <bpmn:startEvent id="start_1" name="发起" />
                <bpmn:userTask id="dept_approve" name="部门主管审批" />
                <bpmn:exclusiveGateway id="gw_1" name="金额判断" />
                <bpmn:userTask id="hr_approve" name="HR复核" />
                <bpmn:endEvent id="end_1" name="结束" />
                <bpmn:sequenceFlow id="f1" sourceRef="start_1" targetRef="dept_approve" />
                <bpmn:sequenceFlow id="f2" sourceRef="dept_approve" targetRef="gw_1" />
                <bpmn:sequenceFlow id="f3" name="通过" sourceRef="gw_1" targetRef="hr_approve" />
                <bpmn:sequenceFlow id="f4" sourceRef="hr_approve" targetRef="end_1" />
              </bpmn:process>
              <bpmndi:BPMNDiagram id="diag1">
                <bpmndi:BPMNPlane id="plane1" bpmnElement="proc1">
                  <bpmndi:BPMNShape id="s1" bpmnElement="start_1"><dc:Bounds x="100" y="120" width="36" height="36" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="s2" bpmnElement="dept_approve"><dc:Bounds x="200" y="98" width="120" height="80" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="s3" bpmnElement="gw_1"><dc:Bounds x="370" y="113" width="50" height="50" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="s4" bpmnElement="hr_approve"><dc:Bounds x="480" y="98" width="120" height="80" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNShape id="s5" bpmnElement="end_1"><dc:Bounds x="660" y="120" width="36" height="36" /></bpmndi:BPMNShape>
                  <bpmndi:BPMNEdge id="e1" bpmnElement="f1"><di:waypoint x="136" y="138" /><di:waypoint x="200" y="138" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="e2" bpmnElement="f2"><di:waypoint x="320" y="138" /><di:waypoint x="370" y="138" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="e3" bpmnElement="f3"><di:waypoint x="420" y="138" /><di:waypoint x="480" y="138" /></bpmndi:BPMNEdge>
                  <bpmndi:BPMNEdge id="e4" bpmnElement="f4"><di:waypoint x="600" y="138" /><di:waypoint x="660" y="138" /></bpmndi:BPMNEdge>
                </bpmndi:BPMNPlane>
              </bpmndi:BPMNDiagram>
            </bpmn:definitions>
        """.trimIndent()

        val activities = listOf(
            WorkflowActivityState(activityId = "start_1", activityName = "发起", activityType = "startEvent", status = "COMPLETED"),
            WorkflowActivityState(activityId = "dept_approve", activityName = "部门主管审批", activityType = "userTask", status = "COMPLETED"),
            WorkflowActivityState(activityId = "gw_1", activityName = "金额判断", activityType = "exclusiveGateway", status = "COMPLETED"),
            // Same node had a prior COMPLETED run and now an ACTIVE run -> ACTIVE must win
            WorkflowActivityState(activityId = "hr_approve", activityName = "HR复核", activityType = "userTask", status = "COMPLETED"),
            WorkflowActivityState(activityId = "hr_approve", activityName = "HR复核", activityType = "userTask", status = "ACTIVE")
        )

        val diagram = BpmnDiagramParser.parse(xml, activities, activeActivityIds = listOf("hr_approve"))
        assertNotNull(diagram)
        assertEquals(5, diagram.nodes.size)
        assertEquals(4, diagram.edges.size)

        val byId = diagram.nodes.associateBy { it.id }
        assertEquals(BpmnNodeKind.START_EVENT, byId["start_1"]?.kind)
        assertEquals("COMPLETED", byId["start_1"]?.status)
        assertEquals(BpmnNodeKind.USER_TASK, byId["dept_approve"]?.kind)
        assertEquals("部门主管审批", byId["dept_approve"]?.name)
        assertEquals("COMPLETED", byId["dept_approve"]?.status)
        assertEquals(BpmnNodeKind.GATEWAY_EXCLUSIVE, byId["gw_1"]?.kind)
        assertEquals("ACTIVE", byId["hr_approve"]?.status)
        assertEquals("PENDING", byId["end_1"]?.status)
        assertEquals("通过", diagram.edges.first { it.id == "f3" }.name)
    }

    @Test
    fun parsesOmgdcPrefixAndAutoLayoutsWhenDiagramCoordinatesAbsent() {
        val xmlNoDi = """
            <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL">
              <process id="p2">
                <startEvent id="s" name="Start" />
                <userTask id="t1" name="审批节点" />
                <endEvent id="e" name="End" />
                <sequenceFlow id="sf1" sourceRef="s" targetRef="t1" />
                <sequenceFlow id="sf2" sourceRef="t1" targetRef="e" />
              </process>
            </definitions>
        """.trimIndent()

        val diagram = BpmnDiagramParser.parse(
            bpmnXml = xmlNoDi,
            activities = listOf(
                WorkflowActivityState(activityId = "s", status = "COMPLETED"),
                WorkflowActivityState(activityId = "t1", status = "REJECTED")
            ),
            activeActivityIds = emptyList()
        )
        assertNotNull(diagram)
        assertEquals(3, diagram.nodes.size)
        assertEquals(2, diagram.edges.size)
        val byId = diagram.nodes.associateBy { it.id }
        assertEquals("REJECTED", byId["t1"]?.status)
        assertTrue((byId["t1"]?.x ?: 0f) > (byId["s"]?.x ?: 0f))
        assertTrue((byId["e"]?.x ?: 0f) > (byId["t1"]?.x ?: 0f))
    }

    @Test
    fun fallsBackToActivitiesTimelineWhenXmlMissing() {
        val diagram = BpmnDiagramParser.parse(
            bpmnXml = null,
            activities = listOf(
                WorkflowActivityState(activityId = "a1", activityName = "提交", activityType = "startEvent", status = "COMPLETED"),
                WorkflowActivityState(activityId = "a2", activityName = "经理审批", activityType = "userTask", status = "ACTIVE")
            ),
            activeActivityIds = listOf("a2")
        )
        assertNotNull(diagram)
        assertEquals(2, diagram.nodes.size)
        assertEquals(1, diagram.edges.size)
        assertEquals("ACTIVE", diagram.nodes[1].status)
    }
}
