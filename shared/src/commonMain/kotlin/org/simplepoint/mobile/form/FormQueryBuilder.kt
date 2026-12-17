package org.simplepoint.mobile.form

import kotlinx.serialization.json.JsonPrimitive

/**
 * Type-safe {@code $query} AST builder for {@code POST /app/runtime/applications/{app}/pages/{page}/records/query}.
 * Enforces SimplePoint platform table pagination standards ({50, 100, 200, 500}, default 50) and
 * excludes hidden/non-searchable fields from keyword queries.
 */
object FormQueryBuilder {

    val ALLOWED_PAGE_SIZES: Set<Int> = setOf(20, 50, 100, 200, 500)
    const val DEFAULT_PAGE_SIZE: Int = 50
    const val MOBILE_DEFAULT_PAGE_SIZE: Int = 20

    fun normalizePageSize(requested: Int): Int =
        if (requested in ALLOWED_PAGE_SIZES) requested else DEFAULT_PAGE_SIZE

    fun buildListQuery(
        document: ApplicationFormRuntimeDocument,
        page: Int = 0,
        size: Int = DEFAULT_PAGE_SIZE,
        keyword: String? = null,
        extraFilters: List<ApplicationFormRecordFilter> = emptyList(),
        sorts: List<ApplicationFormRecordSort> = emptyList()
    ): ApplicationFormRecordPageQuery {
        val clauses = mutableListOf<ApplicationFormRecordFilter>()
        val trimmedKeyword = keyword?.trim().orEmpty()
        if (trimmedKeyword.isNotEmpty()) {
            val fieldComponents = MobileFormLayoutFlattener.indexFieldComponents(document)
            val searchableStringFields = document.fields
                .filter { field ->
                    field.access?.edit != FormFieldAccess.EditMode.HIDDEN &&
                        field.referenceValueMode != "LIVE" &&
                        field.reference == null &&
                        (field.type == FormFieldType.STRING || field.type == FormFieldType.TEXT) &&
                        fieldComponents[field.fieldId]?.let {
                            IdentityDirectoryCodec.kindForComponent(it.componentType) == null
                        } != false
                }
                .take(6)
            if (searchableStringFields.isNotEmpty()) {
                val likePredicates = searchableStringFields.map { field ->
                    ApplicationFormRecordFilter(
                        operator = ApplicationFormRecordFilterOperator.LIKE,
                        fieldId = field.fieldId,
                        values = listOf(JsonPrimitive(trimmedKeyword))
                    )
                }
                clauses.add(
                    if (likePredicates.size == 1) likePredicates.first()
                    else ApplicationFormRecordFilter(
                        operator = ApplicationFormRecordFilterOperator.OR,
                        children = likePredicates
                    )
                )
            }
        }
        clauses.addAll(extraFilters)

        val combinedFilter = when (clauses.size) {
            0 -> null
            1 -> clauses.first()
            else -> ApplicationFormRecordFilter(
                operator = ApplicationFormRecordFilterOperator.AND,
                children = clauses
            )
        }

        // Send empty fieldIds (matching Web recordTableModel.ts) so the server projects all
        // authorized persistent visible fields and never rejects transient LIVE-mapped fields.
        return ApplicationFormRecordPageQuery(
            page = page.coerceAtLeast(0),
            size = normalizePageSize(size),
            fieldIds = emptyList(),
            filter = combinedFilter,
            sorts = sorts
        )
    }

    fun equalsFilter(fieldId: String, value: String): ApplicationFormRecordFilter =
        ApplicationFormRecordFilter(
            operator = ApplicationFormRecordFilterOperator.EQUALS,
            fieldId = fieldId,
            values = listOf(JsonPrimitive(value))
        )

    fun betweenFilter(fieldId: String, start: String, end: String): ApplicationFormRecordFilter =
        ApplicationFormRecordFilter(
            operator = ApplicationFormRecordFilterOperator.BETWEEN,
            fieldId = fieldId,
            values = listOf(JsonPrimitive(start), JsonPrimitive(end))
        )
}
