package com.example.ui.detail

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight

@Immutable
data class SyntaxColors(
  val default: Color,
  val keyword: Color,
  val string: Color,
  val comment: Color,
  val number: Color,
  val annotation: Color,
  val type: Color,
  val searchMatchBg: Color,
  val searchActiveBg: Color
)

object SyntaxHighlighter {

  private val kotlinJavaKeywords = setOf(
    "package", "import", "class", "interface", "object", "fun", "val", "var",
    "return", "if", "else", "when", "for", "while", "do", "break", "continue",
    "try", "catch", "finally", "throw", "true", "false", "null", "this", "super",
    "private", "protected", "public", "internal", "override", "abstract", "open",
    "sealed", "data", "enum", "companion", "suspend", "inline", "reified", "in",
    "out", "is", "as", "by", "init", "lateinit", "const", "typealias", "void",
    "static", "final", "extends", "implements", "new", "switch", "case", "default"
  )

  private val jsTsKeywords = setOf(
    "import", "export", "from", "const", "let", "var", "function", "return",
    "if", "else", "switch", "case", "default", "for", "while", "do", "break",
    "continue", "try", "catch", "finally", "throw", "new", "class", "extends",
    "implements", "interface", "type", "enum", "async", "await", "true", "false",
    "null", "undefined", "this", "super", "typeof", "instanceof", "as", "readonly"
  )

  private val pythonKeywords = setOf(
    "def", "class", "import", "from", "as", "return", "if", "elif", "else",
    "for", "while", "break", "continue", "pass", "try", "except", "finally",
    "raise", "with", "yield", "lambda", "and", "or", "not", "in", "is", "True",
    "False", "None", "async", "await", "global", "nonlocal", "self"
  )

  private val goRustKeywords = setOf(
    "package", "import", "func", "fn", "let", "mut", "var", "const", "type",
    "struct", "interface", "trait", "impl", "enum", "match", "switch", "case",
    "if", "else", "for", "while", "loop", "return", "break", "continue", "defer",
    "go", "chan", "select", "pub", "use", "mod", "crate", "true", "false", "nil",
    "null", "Some", "None", "Ok", "Err", "async", "await", "unsafe", "where"
  )

  private val cCppKeywords = setOf(
    "include", "define", "if", "else", "switch", "case", "default", "for",
    "while", "do", "return", "break", "continue", "struct", "class", "enum",
    "namespace", "using", "template", "typename", "public", "private", "protected",
    "virtual", "const", "static", "extern", "void", "int", "float", "double",
    "char", "bool", "auto", "true", "false", "nullptr", "NULL", "new", "delete"
  )

  private val shellKeywords = setOf(
    "if", "then", "else", "elif", "fi", "for", "in", "do", "done", "while",
    "case", "esac", "function", "return", "export", "local", "echo", "exit",
    "true", "false", "set", "cd", "source"
  )

  enum class Language {
    KOTLIN_JAVA, JS_TS, PYTHON, GO_RUST, C_CPP, SHELL, JSON, YAML, MARKUP, PLAIN
  }

  fun detectLanguage(fileName: String): Language {
    val ext = fileName.substringAfterLast('.', "").lowercase()
    return when (ext) {
      "kt", "kts", "java", "gradle", "groovy" -> Language.KOTLIN_JAVA
      "js", "jsx", "ts", "tsx", "mjs", "cjs", "dart", "swift" -> Language.JS_TS
      "py", "pyw" -> Language.PYTHON
      "go", "rs" -> Language.GO_RUST
      "c", "h", "cpp", "hpp", "cc", "cs" -> Language.C_CPP
      "sh", "bash", "zsh" -> Language.SHELL
      "json" -> Language.JSON
      "yml", "yaml", "toml", "properties" -> Language.YAML
      "xml", "html", "htm", "svg" -> Language.MARKUP
      else -> Language.PLAIN
    }
  }

  fun languageBadge(fileName: String): String {
    val ext = fileName.substringAfterLast('.', "").lowercase()
    return when (ext) {
      "kt", "kts" -> "Kotlin"
      "java" -> "Java"
      "js", "mjs", "cjs" -> "JavaScript"
      "jsx" -> "JSX"
      "ts" -> "TypeScript"
      "tsx" -> "TSX"
      "py", "pyw" -> "Python"
      "go" -> "Go"
      "rs" -> "Rust"
      "c", "h" -> "C"
      "cpp", "hpp", "cc" -> "C++"
      "cs" -> "C#"
      "swift" -> "Swift"
      "dart" -> "Dart"
      "sh", "bash", "zsh" -> "Shell"
      "json" -> "JSON"
      "yml", "yaml" -> "YAML"
      "toml" -> "TOML"
      "xml" -> "XML"
      "html", "htm" -> "HTML"
      "md" -> "Markdown"
      "gradle" -> "Gradle"
      else -> ext.uppercase().ifEmpty { "Texto" }
    }
  }

  fun defaultColors(darkTheme: Boolean): SyntaxColors = if (darkTheme) {
    SyntaxColors(
      default = Color(0xFFE6EDF3),
      keyword = Color(0xFFFF7B72),
      string = Color(0xFFA5D6FF),
      comment = Color(0xFF8B949E),
      number = Color(0xFF79C0FF),
      annotation = Color(0xFFD2A8FF),
      type = Color(0xFFFFA657),
      searchMatchBg = Color(0x66E3B341),
      searchActiveBg = Color(0xFFE3B341)
    )
  } else {
    SyntaxColors(
      default = Color(0xFF1F2328),
      keyword = Color(0xFFCF222E),
      string = Color(0xFF0A3069),
      comment = Color(0xFF6E7781),
      number = Color(0xFF0550AE),
      annotation = Color(0xFF8250DF),
      type = Color(0xFF953800),
      searchMatchBg = Color(0x55E3B341),
      searchActiveBg = Color(0xFFFFD33D)
    )
  }

  fun highlightLine(
    line: String,
    language: Language,
    colors: SyntaxColors,
    searchQuery: String = "",
    isActiveMatchLine: Boolean = false
  ): AnnotatedString = buildAnnotatedString {
    append(line)
    if (line.isEmpty()) return@buildAnnotatedString

    val keywords = when (language) {
      Language.KOTLIN_JAVA -> kotlinJavaKeywords
      Language.JS_TS -> jsTsKeywords
      Language.PYTHON -> pythonKeywords
      Language.GO_RUST -> goRustKeywords
      Language.C_CPP -> cCppKeywords
      Language.SHELL -> shellKeywords
      else -> emptySet()
    }

    val slashComments = language in setOf(
      Language.KOTLIN_JAVA, Language.JS_TS, Language.GO_RUST, Language.C_CPP
    )
    val hashComments = language in setOf(Language.PYTHON, Language.SHELL, Language.YAML)

    val trimmed = line.trimStart()
    val isFullComment = (slashComments && (trimmed.startsWith("//") || trimmed.startsWith("/*") || trimmed.startsWith("*"))) ||
      (hashComments && trimmed.startsWith("#")) ||
      (language == Language.MARKUP && trimmed.startsWith("<!--"))

    if (isFullComment) {
      addStyle(SpanStyle(color = colors.comment), 0, line.length)
    } else if (language == Language.MARKUP) {
      val tagRegex = Regex("</?[A-Za-z][A-Za-z0-9:_-]*|/?>")
      tagRegex.findAll(line).forEach { m ->
        addStyle(SpanStyle(color = colors.keyword), m.range.first, m.range.last + 1)
      }
      val attrValueRegex = Regex("\"[^\"]*\"|'[^']*'")
      attrValueRegex.findAll(line).forEach { m ->
        addStyle(SpanStyle(color = colors.string), m.range.first, m.range.last + 1)
      }
    } else if (language == Language.JSON || language == Language.YAML) {
      val keyRegex = if (language == Language.JSON) {
        Regex("\"([^\"\\\\]|\\\\.)*\"(?=\\s*:)")
      } else {
        Regex("^\\s*[A-Za-z0-9_.-]+(?=\\s*:)")
      }
      val strRegex = Regex("\"([^\"\\\\]|\\\\.)*\"|'([^'\\\\]|\\\\.)*'")
      val numRegex = Regex("\\b\\d+(\\.\\d+)?\\b|\\b(true|false|null)\\b")
      numRegex.findAll(line).forEach { m ->
        addStyle(SpanStyle(color = colors.number), m.range.first, m.range.last + 1)
      }
      strRegex.findAll(line).forEach { m ->
        addStyle(SpanStyle(color = colors.string), m.range.first, m.range.last + 1)
      }
      keyRegex.findAll(line).forEach { m ->
        addStyle(SpanStyle(color = colors.annotation), m.range.first, m.range.last + 1)
      }
    } else if (language != Language.PLAIN) {
      // Tokenize code line safely so strings and comments override keywords
      var i = 0
      val n = line.length
      while (i < n) {
        val ch = line[i]
        when {
          slashComments && ch == '/' && i + 1 < n && line[i + 1] == '/' -> {
            addStyle(SpanStyle(color = colors.comment), i, n)
            i = n
          }
          hashComments && ch == '#' -> {
            addStyle(SpanStyle(color = colors.comment), i, n)
            i = n
          }
          ch == '"' || ch == '\'' || ch == '`' -> {
            val quote = ch
            val start = i
            i++
            while (i < n) {
              if (line[i] == '\\' && i + 1 < n) {
                i += 2
                continue
              }
              if (line[i] == quote) {
                i++
                break
              }
              i++
            }
            addStyle(SpanStyle(color = colors.string), start, i)
          }
          ch == '@' && i + 1 < n && line[i + 1].isLetter() -> {
            val start = i
            i++
            while (i < n && (line[i].isLetterOrDigit() || line[i] == '_')) i++
            addStyle(SpanStyle(color = colors.annotation), start, i)
          }
          ch.isDigit() -> {
            val start = i
            while (i < n && (line[i].isLetterOrDigit() || line[i] == '.' || line[i] == '_')) i++
            addStyle(SpanStyle(color = colors.number), start, i)
          }
          ch.isLetter() || ch == '_' -> {
            val start = i
            while (i < n && (line[i].isLetterOrDigit() || line[i] == '_')) i++
            val word = line.substring(start, i)
            when {
              word in keywords -> addStyle(
                SpanStyle(color = colors.keyword, fontWeight = FontWeight.Medium),
                start,
                i
              )
              word.first().isUpperCase() && word.any { it.isLowerCase() } -> addStyle(
                SpanStyle(color = colors.type),
                start,
                i
              )
            }
          }
          else -> i++
        }
      }
    }

    // Highlight search query matches on top
    val q = searchQuery.trim()
    if (q.isNotEmpty()) {
      val lowerLine = line.lowercase()
      val lowerQ = q.lowercase()
      var startIdx = 0
      val bg = if (isActiveMatchLine) colors.searchActiveBg else colors.searchMatchBg
      while (true) {
        val idx = lowerLine.indexOf(lowerQ, startIdx)
        if (idx < 0) break
        addStyle(
          SpanStyle(
            background = bg,
            color = if (isActiveMatchLine) Color(0xFF0D1117) else colors.default,
            fontWeight = FontWeight.Bold
          ),
          idx,
          idx + lowerQ.length
        )
        startIdx = idx + lowerQ.length
      }
    }
  }
}
