package qfun.script.ide.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.commonmark.node.*
import org.commonmark.parser.Parser

@Composable
fun MarkdownViewer(content: String, modifier: Modifier = Modifier, contentColor: Color = MaterialTheme.colorScheme.onSurface) {
    val parser = remember { Parser.builder().build() }
    val document = remember(content) { parser.parse(content) }
    val renderNodes = remember(document) { flattenNodes(document) }

    SelectionContainer {
        LazyColumn(modifier = modifier, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(renderNodes) { node -> RenderNode(node, contentColor) }
        }
    }
}

private fun flattenNodes(node: Node): List<Node> {
    val list = mutableListOf<Node>()
    var child = node.firstChild
    while (child != null) { list.add(child); child = child.next }
    return list
}

@Composable
private fun RenderNode(node: Node, color: Color) {
    when (node) {
        is Heading -> {
            val style = when (node.level) {
                1 -> MaterialTheme.typography.headlineMedium
                2 -> MaterialTheme.typography.titleLarge
                else -> MaterialTheme.typography.titleMedium
            }.copy(fontWeight = FontWeight.Bold)
            Text(extractText(node), style = style, color = color, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
            if (node.level <= 2) HorizontalDivider(color = color.copy(alpha = 0.2f))
        }
        is Paragraph -> Text(buildStyledText(node), style = MaterialTheme.typography.bodyMedium, color = color, lineHeight = 24.sp)
        is FencedCodeBlock -> CodeBlock(node.literal)
        is IndentedCodeBlock -> CodeBlock(node.literal)
        is BulletList -> ListBlock(node, color, false)
        is OrderedList -> ListBlock(node, color, true)
        is BlockQuote -> QuoteBlock(node, color)
    }
}

@Composable
private fun CodeBlock(code: String) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            Text(code.trimEnd(), fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(12.dp))
        }
    }
}

@Composable
private fun QuoteBlock(quote: BlockQuote, color: Color) {
    Row(Modifier.padding(vertical = 4.dp)) {
        Box(Modifier.width(4.dp).height(IntrinsicSize.Min).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)))
        Spacer(Modifier.width(8.dp))
        Column {
            var child = quote.firstChild
            while (child != null) { RenderNode(child, color.copy(alpha = 0.8f)); child = child.next }
        }
    }
}

@Composable
private fun ListBlock(list: ListBlock, color: Color, ordered: Boolean) {
    var item = list.firstChild; var idx = 1
    Column {
        while (item is ListItem) {
            Row {
                Text(if(ordered) "$idx." else "•", fontWeight = FontWeight.Bold, color = color, modifier = Modifier.width(24.dp))
                Column {
                    var child = item.firstChild
                    while (child != null) { RenderNode(child, color); child = child.next }
                }
            }
            item = item.next; idx++
        }
    }
}

private fun buildStyledText(node: Node) = buildAnnotatedString { visitChildren(node) }
private fun androidx.compose.ui.text.AnnotatedString.Builder.visitChildren(node: Node) {
    var child = node.firstChild
    while (child != null) {
        when (child) {
            is Text -> append(child.literal)
            is Emphasis -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { visitChildren(child) }
            is StrongEmphasis -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { visitChildren(child) }
            is Code -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = Color(0x20888888))) { append(" ${child.literal} ") }
            is HardLineBreak -> append("\n")
            is SoftLineBreak -> append(" ")
            else -> visitChildren(child)
        }
        child = child.next
    }
}
private fun extractText(node: Node): String {
    val sb = StringBuilder(); var child = node.firstChild
    while (child != null) { if (child is Text) sb.append(child.literal) else sb.append(extractText(child)); child = child.next }
    return sb.toString()
}