package com.lockbox.app.core

import android.content.Context

object KaoyanWordBank {
    fun loadFromAssets(context: Context): List<KaoyanWord> {
        return try {
            context.assets.open("kaoyan_words.txt").bufferedReader().useLines { lines ->
                lines.mapNotNull { line ->
                    val idx = line.indexOf('|')
                    if (idx > 0 && idx < line.length - 1) {
                        KaoyanWord(line.substring(0, idx).trim(), line.substring(idx + 1).trim())
                    } else null
                }.toList()
            }
        } catch (_: Exception) {
            listOf(
                KaoyanWord("abandon", "v. 放弃，抛弃"),
                KaoyanWord("abstract", "adj. 抽象的；n. 摘要"),
                KaoyanWord("abundant", "adj. 丰富的，充裕的"),
                KaoyanWord("accelerate", "v. 加速，促进"),
            )
        }
    }
}
