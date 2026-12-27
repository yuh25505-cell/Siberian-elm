package com.baiyu.phone.ui.call

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/** 真实摄像头画面。调用前要先拿到相机权限。onView 把画面控件交出去，用来截图。 */
@Composable
internal fun CameraView(front: Boolean, modifier: Modifier, onView: (TextureView) -> Unit = {}) {
    key(front) {
        AndroidView(
            factory = { ctx ->
                TextureView(ctx).also {
                    it.surfaceTextureListener = CameraListener(it, front)
                    onView(it)
                }
            },
            modifier = modifier,
        )
    }
}

private class CameraListener(private val view: TextureView, private val front: Boolean) : TextureView.SurfaceTextureListener {
    private var device: CameraDevice? = null
    private var closed = false

    /** 画面是竖着的 3:4，按“裁切填满”显示，不拉伸。 */
    private fun fit(w: Int, h: Int) {
        if (w == 0 || h == 0) return
        val ratio = w.toFloat() / h
        val m = Matrix()
        if (ratio < 0.75f) m.setScale(0.75f / ratio, 1f, w / 2f, h / 2f) else m.setScale(1f, ratio / 0.75f, w / 2f, h / 2f)
        view.setTransform(m)
    }

    @SuppressLint("MissingPermission")
    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        fit(width, height)
        texture.setDefaultBufferSize(640, 480)
        val surface = Surface(texture)
        val handler = Handler(Looper.getMainLooper())
        val manager = view.context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val facing = if (front) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
        runCatching {
            val id = manager.cameraIdList.firstOrNull {
                manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == facing
            } ?: return
            manager.openCamera(id, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    if (closed) {
                        camera.close()
                        return
                    }
                    device = camera
                    start(camera, surface, handler)
                }

                override fun onDisconnected(camera: CameraDevice) = camera.close()

                override fun onError(camera: CameraDevice, error: Int) = camera.close()
            }, handler)
        }
    }

    @Suppress("DEPRECATION")
    private fun start(camera: CameraDevice, surface: Surface, handler: Handler) {
        runCatching {
            camera.createCaptureSession(listOf(surface), object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(session: CameraCaptureSession) {
                    runCatching {
                        val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
                        request.addTarget(surface)
                        session.setRepeatingRequest(request.build(), null, handler)
                    }
                }

                override fun onConfigureFailed(session: CameraCaptureSession) = Unit
            }, handler)
        }
    }

    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = fit(width, height)

    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        closed = true
        device?.close()
        device = null
        return true
    }

    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
}
