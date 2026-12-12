/*
 *   Copyright 2020–2026 Leon Latsch
 *
 *   Licensed under the Apache License, Version 2.0 (the "License");
 *   you may not use this file except in compliance with the License.
 *   You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *   Unless required by applicable law or agreed to in writing, software
 *   distributed under the License is distributed on an "AS IS" BASIS,
 *   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *   See the License for the specific language governing permissions and
 *   limitations under the License.
 */

package dev.leonlatsch.photok.transcoding.compose

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import dev.leonlatsch.photok.model.database.entity.Photo
import dev.leonlatsch.photok.model.database.entity.PhotoType
import dev.leonlatsch.photok.transcoding.compose.model.EncryptedImageRequestData
import dev.leonlatsch.photok.transcoding.data.SubSamplingImageSourceFactory
import kotlinx.coroutines.flow.Flow
import me.saket.telephoto.zoomable.ZoomableImage
import me.saket.telephoto.zoomable.ZoomableImageSource
import me.saket.telephoto.zoomable.ZoomableState
import me.saket.telephoto.zoomable.rememberZoomableImageState

val PhotoType.supportsSubSampling: Boolean
    get() = when (this) {
        PhotoType.JPEG,
        PhotoType.PNG,
        PhotoType.HEIC -> true

        PhotoType.UNDEFINED,
        PhotoType.GIF,
        PhotoType.WEBP,
        PhotoType.MP4,
        PhotoType.MPEG,
        PhotoType.WEBM,
        PhotoType.MOV,
        PhotoType.MKV -> false
    }

@Composable
fun SubSampledImage(
    photo: Photo,
    zoomableState: ZoomableState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sourceFactory = LocalSubSamplingImageSourceFactory.current
    val image = remember(photo) { SubSampledImageSource(photo, sourceFactory) }
    val imageState = rememberZoomableImageState(zoomableState)

    Box(modifier = modifier.fillMaxSize()) {
        if (!imageState.isImageDisplayedInFullQuality) {
            Thumbnail(photo = photo)
        }

        ZoomableImage(
            image = image,
            contentDescription = photo.fileName,
            state = imageState,
            onClick = { onClick() },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun Thumbnail(photo: Photo) {
    val requestData = remember(photo) {
        EncryptedImageRequestData.Thumbnail(
            uuid = photo.uuid,
            type = photo.type,
        )
    }

    Image(
        painter = rememberEncryptedImagePainter(
            data = requestData,
            placeholder = android.R.color.black,
            placeholderMemoryCacheKey = requestData.memoryCacheKey,
        ),
        contentDescription = null,
        modifier = Modifier.fillMaxSize(),
    )
}

private class SubSampledImageSource(
    private val photo: Photo,
    private val sourceFactory: SubSamplingImageSourceFactory,
) : ZoomableImageSource {

    @Composable
    override fun resolve(canvasSize: Flow<Size>): ZoomableImageSource.ResolveResult {
        val source = remember { sourceFactory.create(photo) }

        return ZoomableImageSource.ResolveResult(
            delegate = ZoomableImageSource.SubSamplingDelegate(source),
        )
    }
}
