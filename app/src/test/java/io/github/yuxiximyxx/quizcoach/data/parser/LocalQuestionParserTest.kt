package io.github.yuxiximyxx.quizcoach.data.parser

import io.github.yuxiximyxx.quizcoach.data.db.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalQuestionParserTest {

    @Test
    fun parse40QuestionMarkdown_succeedsWithZeroErrors() {
        val md = buildString {
            appendLine("# 计算机基础 40 题模拟卷")
            appendLine()
            appendLine("## 操作系统")
            for (i in 1..20) {
                val isMulti = i % 5 == 0
                appendLine("$i. 操作系统第 $i 题：关于进程与线程调度说法正确的是？")
                appendLine("A. 选项A说明 $i")
                appendLine("B. 选项B说明 $i")
                appendLine("C. 选项C说明 $i")
                appendLine("D. 选项D说明 $i")
                appendLine(if (isMulti) "答案：AC" else "答案：B")
                appendLine("解析：这是第 $i 题的本地参考解析。")
                appendLine()
            }
            appendLine("## 计算机网络")
            for (i in 21..40) {
                appendLine("$i. 计算机网络第 $i 题：关于 TCP/HTTP 协议正确的是？")
                appendLine("A. 报文首部 $i   B. 三次握手 $i   C. 拥塞控制 $i   D. 状态码 $i")
                appendLine("知识点：传输层协议")
                appendLine()
            }
            appendLine("## 参考答案")
            for (i in 21..40) {
                val ans = if (i % 4 == 0) "ABD" else "C"
                append("$i. $ans  ")
            }
        }

        val outcome = LocalQuestionParser.parseMarkdownOrText(md, "fallback")
        assertEquals("计算机基础 40 题模拟卷", outcome.suggestedTitle)
        assertEquals(40, outcome.drafts.size)
        assertTrue(outcome.drafts.none { it.needsFix })

        // 前 20 题继承章节标题知识点
        assertEquals("操作系统", outcome.drafts[0].knowledgePoint)
        assertEquals(QuestionType.SINGLE, outcome.drafts[0].type)
        assertEquals(listOf("B"), outcome.drafts[0].correctAnswers)

        // 第 5 题多选
        assertEquals(QuestionType.MULTIPLE, outcome.drafts[4].type)
        assertEquals(listOf("A", "C"), outcome.drafts[4].correctAnswers)

        // 后 20 题单行多选项 + 显式知识点 + 文末参考答案
        assertEquals("传输层协议", outcome.drafts[20].knowledgePoint)
        assertEquals(4, outcome.drafts[20].options.size)
        assertEquals(listOf("C"), outcome.drafts[20].correctAnswers)
        assertEquals(QuestionType.MULTIPLE, outcome.drafts[23].type)
        assertEquals(listOf("A", "B", "D"), outcome.drafts[23].correctAnswers)
    }

    @Test
    fun parseJson_supportsObjectWrapperAndFlexibleFields() {
        val jsonStr = """
            {
              "title": "数据结构测验",
              "questions": [
                {
                  "question": "栈的特性是什么？",
                  "options": ["A. 先进先出", "B. 后进先出", "C. 随机访问", "D. 双向插入"],
                  "answer": "B",
                  "topic": "栈与队列",
                  "explanation": "LIFO"
                },
                {
                  "stem": "以下属于线性结构的有？",
                  "choices": {"A": "数组", "B": "链表", "C": "二叉树", "D": "图"},
                  "correctAnswers": ["A", "B"],
                  "type": "MULTIPLE",
                  "knowledgePoint": "线性表"
                }
              ]
            }
        """.trimIndent()

        val outcome = LocalQuestionParser.parseJson(jsonStr)
        assertEquals("数据结构测验", outcome.suggestedTitle)
        assertEquals(2, outcome.drafts.size)
        assertFalse(outcome.drafts[0].needsFix)
        assertEquals(listOf("B"), outcome.drafts[0].correctAnswers)
        assertEquals(QuestionType.MULTIPLE, outcome.drafts[1].type)
        assertEquals(listOf("A", "B"), outcome.drafts[1].correctAnswers)
    }

    @Test
    fun missingAnswer_flagsDraftForManualFix() {
        val md = """
            1. 缺少答案的题目
            A. 选项一
            B. 选项二
        """.trimIndent()
        val outcome = LocalQuestionParser.parseMarkdownOrText(md)
        assertEquals(1, outcome.drafts.size)
        assertTrue(outcome.drafts[0].needsFix)
        assertEquals("未识别到正确答案", outcome.drafts[0].validationError)
    }

    @Test
    fun splitIntoAiChunks_splits40QuestionsCleanly() {
        val md = (1..40).joinToString("\n\n") { i ->
            "$i. 题干 $i\nA. a\nB. b\nC. c\nD. d\n答案：A"
        }
        val chunks = LocalQuestionParser.splitIntoAiChunks(md, maxCharsPerChunk = 4500, maxQuestionsPerChunk = 15)
        assertTrue(chunks.size >= 3)
        val reParsedCount = chunks.sumOf { LocalQuestionParser.parseMarkdownOrText(it).drafts.size }
        assertEquals(40, reParsedCount)
    }

    @Test
    fun noRegexUsesLookbehind_androidIcuSafe() {
        // Android ICU 正则引擎禁止不定长逆序环视 (?<=...)，用反射校验 LocalQuestionParser 所有 Regex 字段
        val regexFields = LocalQuestionParser::class.java.declaredFields
            .filter { it.type == Regex::class.java }
        assertTrue(regexFields.isNotEmpty())
        regexFields.forEach { field ->
            field.isAccessible = true
            val regex = field.get(LocalQuestionParser) as Regex
            assertFalse(
                "Regex ${field.name} must not use lookbehind: ${regex.pattern}",
                regex.pattern.contains("(?<=") || regex.pattern.contains("(?<!"),
            )
        }
    }

    @Test
    fun suggestedPointsPerQuestion_calculatesCleanDefaultsFrom100() {
        assertEquals(2.5, io.github.yuxiximyxx.quizcoach.data.prefs.suggestedPointsPerQuestion(40), 0.001)
        assertEquals(2.0, io.github.yuxiximyxx.quizcoach.data.prefs.suggestedPointsPerQuestion(50), 0.001)
        assertEquals(5.0, io.github.yuxiximyxx.quizcoach.data.prefs.suggestedPointsPerQuestion(20), 0.001)
        assertEquals(1.0, io.github.yuxiximyxx.quizcoach.data.prefs.suggestedPointsPerQuestion(100), 0.001)
        assertEquals(3.3, io.github.yuxiximyxx.quizcoach.data.prefs.suggestedPointsPerQuestion(30), 0.001)
    }

    @Test
    fun parseSingleSpaceInlineOptions_userJavaFinalSample() {
        val md = """
            1. Java中，下列关于final的说法正确的是？
            A. final修饰的类可以被继承 B. final修饰的方法可以被重写 C. final修饰的变量赋值后不可改变 D. final修饰的变量必须在声明时赋值
            答案：C
        """.trimIndent()

        val outcome = LocalQuestionParser.parseMarkdownOrText(md)
        assertEquals(1, outcome.drafts.size)
        val q = outcome.drafts.first()
        assertFalse(q.needsFix)
        assertEquals(4, q.options.size)
        assertEquals("A", q.options[0].label)
        assertEquals("final修饰的类可以被继承", q.options[0].text)
        assertEquals("B", q.options[1].label)
        assertEquals("final修饰的方法可以被重写", q.options[1].text)
        assertEquals("C", q.options[2].label)
        assertEquals("final修饰的变量赋值后不可改变", q.options[2].text)
        assertEquals("D", q.options[3].label)
        assertEquals("final修饰的变量必须在声明时赋值", q.options[3].text)
        assertEquals(listOf("C"), q.correctAnswers)
    }

    @Test
    fun parseInlineOptions_ignoresEmbeddedCodeDotsAndHandlesTwoPerLineAndBr() {
        val md = """
            1. 关于反射说法正确的是？
            A. 使用 java.lang.String 类 B. 使用 B.class 获取对象
            C．通过 <br> 换行<br>D．使用全角句点
            答案：B
        """.trimIndent()

        val outcome = LocalQuestionParser.parseMarkdownOrText(md)
        assertEquals(1, outcome.drafts.size)
        val q = outcome.drafts.first()
        assertEquals(4, q.options.size)
        assertEquals("使用 java.lang.String 类", q.options[0].text)
        assertEquals("使用 B.class 获取对象", q.options[1].text)
        assertEquals("通过\n换行", q.options[2].text)
        assertEquals("使用全角句点", q.options[3].text)
    }

    @Test
    fun normalizeParsedOptions_splitsCollapsedSingleOptionFromAi() {
        val collapsed = listOf(
            io.github.yuxiximyxx.quizcoach.data.db.OptionItem(
                "A",
                "选项一内容 B. 选项二内容 C. 选项三内容 D. 选项四内容",
            ),
        )
        val normalized = LocalQuestionParser.normalizeParsedOptions(collapsed)
        assertEquals(4, normalized.size)
        assertEquals(listOf("A", "B", "C", "D"), normalized.map { it.label })
        assertEquals("选项一内容", normalized[0].text)
        assertEquals("选项四内容", normalized[3].text)
    }
}
