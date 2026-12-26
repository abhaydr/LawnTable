/*
 * Copyright 2026, LawnTable
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.lawnchair.lawntable.clipboard

/**
 * Pure, strictly offline URL tracking parameter sanitizer.
 *
 * Strips known analytics/tracking query parameters from HTTP/HTTPS URLs while preserving
 * non-tracking query parameters, fragments, and surrounding text in mixed strings.
 */
object UrlTrackingCleaner {

    data class CleanUrlResult(
        val original: String,
        val cleaned: String,
        val removedParams: List<String>,
    ) {
        val wasModified: Boolean get() = removedParams.isNotEmpty()
    }

    val DEFAULT_EXACT_PARAMS: Set<String> = setOf(
        "fbclid",
        "gclid",
        "dclid",
        "gbraid",
        "wbraid",
        "yclid",
        "msclkid",
        "igshid",
        "si",
        "mc_cid",
        "mc_eid",
        "mkt_tok",
        "oly_enc_id",
        "oly_anon_id",
        "_hsenc",
        "_hsmi",
        "vero_id",
        "s_kwcid",
        "wickedid",
        "ref_src",
    )

    val DEFAULT_PREFIX_PARAMS: Set<String> = setOf(
        "utm_",
        "itm_",
        "pk_",
        "mtm_",
    )

    private val URL_REGEX = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)

    /**
     * Parses a comma/newline-separated custom parameter list from preferences.
     */
    fun parseCustomParams(raw: String): Set<String> =
        raw.split(',', ';', '\n', ' ')
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()

    /**
     * Returns true if [input] contains at least one HTTP/HTTPS URL.
     */
    fun containsUrl(input: CharSequence): Boolean = URL_REGEX.containsMatchIn(input)

    /**
     * Cleans tracking parameters from all HTTP/HTTPS URLs found inside [input].
     */
    fun cleanText(
        input: String,
        customParams: Set<String> = emptySet(),
    ): CleanUrlResult {
        if (input.isBlank() || !input.contains('?')) {
            return CleanUrlResult(original = input, cleaned = input, removedParams = emptyList())
        }

        val removed = mutableListOf<String>()
        val cleanedText = URL_REGEX.replace(input) { match ->
            val rawUrl = match.value
            val strippedSuffix = rawUrl.trimEnd('.', ',', ';', ')', ']')
            val trailing = rawUrl.substring(strippedSuffix.length)
            val result = cleanSingleUrl(strippedSuffix, customParams)
            removed.addAll(result.removedParams)
            result.cleaned + trailing
        }

        return CleanUrlResult(
            original = input,
            cleaned = cleanedText,
            removedParams = removed,
        )
    }

    private fun cleanSingleUrl(
        url: String,
        customParams: Set<String>,
    ): CleanUrlResult {
        val hashIndex = url.indexOf('#')
        val withoutFragment = if (hashIndex >= 0) url.substring(0, hashIndex) else url
        val fragment = if (hashIndex >= 0) url.substring(hashIndex) else ""

        val queryIndex = withoutFragment.indexOf('?')
        if (queryIndex < 0) {
            return CleanUrlResult(url, url, emptyList())
        }

        val base = withoutFragment.substring(0, queryIndex)
        val rawQuery = withoutFragment.substring(queryIndex + 1)
        if (rawQuery.isEmpty()) {
            return CleanUrlResult(url, url, emptyList())
        }

        val keptPairs = mutableListOf<String>()
        val removedKeys = mutableListOf<String>()

        for (pair in rawQuery.split('&')) {
            if (pair.isEmpty()) continue
            val eqIndex = pair.indexOf('=')
            val key = if (eqIndex >= 0) pair.substring(0, eqIndex) else pair
            if (isTrackingParam(key, customParams)) {
                removedKeys.add(key)
            } else {
                keptPairs.add(pair)
            }
        }

        if (removedKeys.isEmpty()) {
            return CleanUrlResult(url, url, emptyList())
        }

        val rebuilt = buildString {
            append(base)
            if (keptPairs.isNotEmpty()) {
                append('?')
                append(keptPairs.joinToString("&"))
            }
            append(fragment)
        }
        return CleanUrlResult(url, rebuilt, removedKeys)
    }

    private fun isTrackingParam(key: String, customParams: Set<String>): Boolean {
        val normalized = key.lowercase()
        if (normalized in DEFAULT_EXACT_PARAMS) return true
        if (normalized in customParams) return true
        return DEFAULT_PREFIX_PARAMS.any { normalized.startsWith(it) }
    }
}
