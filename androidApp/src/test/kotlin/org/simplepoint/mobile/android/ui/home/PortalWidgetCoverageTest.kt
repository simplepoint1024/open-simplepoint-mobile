package org.simplepoint.mobile.android.ui.home

import org.junit.Assert.assertTrue
import org.junit.Test

class PortalWidgetCoverageTest {

    @Test
    fun portalDynamicWidgetRegistryCoversAllFourSpaceWidgets() {
        val expectedWidgets = listOf(
            "platform.welcome",
            "platform.quick-apps",
            "platform.quick-links",
            "platform.local-context",
            "platform.section",
            "content.banner-carousel",
            "content.announcements",
            "content.policies",
            "content.news-feed",
            "content.markdown",
            "ai.agent-chat",
            "ai.assistant-entry",
            "workflow.approval-center",
            "personal.schedule-agenda",
            "contacts.team-directory",
            "storage.featured-docs",
            "analytics.dashboard",
            "analytics.widget-slice",
            "app.form-list",
            "app.form-quick-create",
            "app.metric-card",
            "layout.tabs",
            "infra.service-health",
            "infra.mq-overview",
            "infra.service-routes",
            "infra.config-changes",
            "ops.admin-health"
        )
        expectedWidgets.forEach { widgetType ->
            assertTrue(
                "Missing mobile renderer registration for widgetType=$widgetType",
                PORTAL_DYNAMIC_WIDGET_TYPES.contains(widgetType)
            )
        }
    }
}
