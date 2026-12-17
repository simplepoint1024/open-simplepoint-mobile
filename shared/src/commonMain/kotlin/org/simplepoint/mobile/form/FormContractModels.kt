package org.simplepoint.mobile.form

/**
 * Authoritative registry of SimplePoint's 41 versioned (@1) low-code form component identifiers,
 * plus planned Phase 3 location extension, partitioned by mobile delivery tier.
 */
object PlatformFormComponents {

    /** Batch 1: Core layout, inputs, selections, detail sub-tables, attachments, and actions. */
    val BATCH_1_CORE: Set<String> = setOf(
        "layout.form@1",
        "layout.grid@1",
        "layout.group@1",
        "layout.tabs@1",
        "layout.matrix@1",
        "layout.cell@1",
        "display.text@1",
        "display.divider@1",
        "display.image@1",
        "display.alert@1",
        "display.progress@1",
        "display.icon@1",
        "display.markdown@1",
        "field.text@1",
        "field.serial-number@1",
        "field.textarea@1",
        "field.number@1",
        "field.switch@1",
        "field.select@1",
        "field.date@1",
        "field.time@1",
        "field.datetime@1",
        "field.organization@1",
        "field.tenant@1",
        "field.user@1",
        "field.role@1",
        "field.reference@1",
        "field.attachment@1",
        "data.detail@1",
        "action.save@1",
        "action.submit@1",
        "action.reset@1",
        "action.open-dialog@1",
        "action.open-drawer@1",
        "action.close@1",
        "action.apply@1"
    )

    /** Batch 2: Extended and specialized widgets (degrade gracefully with read-only notice in Batch 1). */
    val BATCH_2_EXTENDED: Set<String> = setOf(
        "field.rating@1",
        "field.cascader@1",
        "field.transfer@1",
        "field.json@1",
        "field.schedule-rule@1"
    )

    /** Phase 3 platform extension for geolocation capture & field service / attendance forms. */
    const val FIELD_LOCATION_V1: String = "field.location@1"

    /** Platform standard international / regional phone input component (`PhoneComponentContributor`). */
    const val FIELD_PHONE_V1: String = "field.phone@1"

    /** Platform invoice management picker & split component (`com.simplepoint.invoice`). */
    const val FIELD_INVOICE_V1: String = "field.invoice@1"
}
