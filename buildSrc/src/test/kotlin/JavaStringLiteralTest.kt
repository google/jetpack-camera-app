/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
import kotlin.test.Test
import kotlin.test.assertEquals

class JavaStringLiteralTest {
    @Test
    fun plainValue_isQuoted() {
        assertEquals("\"1.0.393\"", javaStringLiteral("1.0.393"))
    }

    @Test
    fun emptyValue_isAnEmptyLiteral() {
        assertEquals("\"\"", javaStringLiteral(""))
    }

    @Test
    fun quotesAndBackslashes_areEscaped() {
        assertEquals("\"a\\\"b\\\\c\"", javaStringLiteral("a\"b\\c"))
    }

    @Test
    fun controlCharacters_areEscaped() {
        assertEquals("\"a\\nb\\rc\\td\\u0001\"", javaStringLiteral("a\nb\rc\td\u0001"))
    }

    @Test
    fun nonAsciiCharacters_areKept() {
        assertEquals("\"caf\u00e9\"", javaStringLiteral("caf\u00e9"))
    }
}
