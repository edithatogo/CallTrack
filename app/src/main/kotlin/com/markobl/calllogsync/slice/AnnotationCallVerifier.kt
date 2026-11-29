// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

internal fun interface AnnotationCallVerifier {
    suspend fun unchanged(call: CallRecord): Boolean
}
