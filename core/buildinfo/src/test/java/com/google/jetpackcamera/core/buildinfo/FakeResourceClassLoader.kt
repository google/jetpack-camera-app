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
package com.google.jetpackcamera.core.buildinfo

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream

/**
 * A class loader that serves only [resources], keyed by their exact path, and whose resource at
 * [failingPath] throws [IOException] when read. It has no parent, so no other resources are visible.
 */
internal class FakeResourceClassLoader(
    private val resources: Map<String, String> = emptyMap(),
    private val failingPath: String? = null
) : ClassLoader(null) {
    override fun getResourceAsStream(name: String?): InputStream? = when (name) {
        failingPath -> object : InputStream() {
            override fun read(): Int = throw IOException("Simulated read failure")
        }
        else -> resources[name]?.let { ByteArrayInputStream(it.toByteArray(Charsets.UTF_8)) }
    }
}
