// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
internal class CallbackPortabilityViewModel
@Inject
constructor(archive: CallbackArchive, documents: AnnotationDocuments) :
    AuthoredPortabilityViewModel<PortableCallback>(archive, documents)
