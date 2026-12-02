package nt.xenforo.completion

import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.CompletionProvider
import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.openapi.project.DumbService
import com.intellij.psi.PsiElement
import com.intellij.util.ProcessingContext
import nt.xenforo.model.XfAccess
import nt.xenforo.model.XfValueType
import nt.xenforo.php.XfEntityField
import nt.xenforo.php.XfEntityStructures
import nt.xenforo.php.XfEntityValues
import nt.xenforo.psi.XfAccessExpression
import nt.xenforo.psi.XfArrayExpr
import nt.xenforo.psi.XfComparisonExpr
import nt.xenforo.psi.XfExpressionBlock
import nt.xenforo.psi.XfFunctionCallExpr
import nt.xenforo.psi.XfParenExpr
import nt.xenforo.psi.XfStringExpr

private const val IN_ARRAY = "in_array"

object XfColumnValues {
    fun of(host: PsiElement): XfEntityField? {
        if (host !is XfStringExpr || DumbService.isDumb(host.project)) return null
        return when (val parent = host.parent) {
            is XfComparisonExpr -> column(parent.exprList.firstOrNull { it != host })
            is XfArrayExpr -> {
                val call = parent.parent?.parent as? XfFunctionCallExpr ?: return null
                val arguments = call.arguments?.exprList.orEmpty()
                if (call.callName.equals(IN_ARRAY, ignoreCase = true) && arguments.getOrNull(1) == parent) column(arguments.first()) else null
            }
            else -> null
        }
    }

    private fun column(expression: PsiElement?): XfEntityField? = when (expression) {
        is XfAccessExpression -> accessed(expression)
        is XfParenExpr -> column(expression.expr)
        is XfExpressionBlock -> column(expression.expr)
        else -> null
    }

    private fun accessed(expression: XfAccessExpression): XfEntityField? {
        val segment = expression.segments.lastOrNull()?.takeIf { !it.isCall } ?: return null
        val name = segment.name ?: return null
        val project = expression.project
        val owner = XfAccess.ownerType(project, expression, expression.segments.lastIndex) as? XfValueType.PhpObject ?: return null
        return owner.classes.filter { XfEntityStructures.isEntity(project, it) }
            .firstNotNullOfOrNull { XfEntityStructures.field(project, it, name) }
            ?.takeIf { it.values.isNotEmpty() }
    }
}

class XfColumnValueCompletionProvider : CompletionProvider<CompletionParameters>() {
    override fun addCompletions(parameters: CompletionParameters, context: ProcessingContext, result: CompletionResultSet) {
        val host = parameters.position.parent as? XfStringExpr ?: return
        val start = host.valueRange.startOffset
        val caret = parameters.offset - host.textRange.startOffset
        if (caret < start) return
        val field = XfColumnValues.of(host) ?: return
        result.withPrefixMatcher(host.text.substring(start, caret)).addAllElements(XfEntityValues.lookups(field))
    }
}
