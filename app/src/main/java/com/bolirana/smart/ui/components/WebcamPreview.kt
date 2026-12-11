package com.bolirana.smart.ui.components

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.bolirana.smart.MainViewModel

/**
 * Vista previa de la webcam USB (cámara externa vía CameraX; si no hay, la frontal/trasera del equipo).
 * Registra en el ViewModel la acción que toma la foto.
 */
@Composable
fun WebcamPreview(vm: MainViewModel, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val tick by vm.permissionTick.collectAsState()
    val granted = remember(tick) {
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }
    var status by remember { mutableStateOf("INICIANDO CÁMARA...") }

    LaunchedEffect(granted) {
        if (!granted) (ctx as? Activity)?.requestPermissions(arrayOf(Manifest.permission.CAMERA), 2)
    }

    Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        if (granted) {
            val previewView = remember { PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
            DisposableEffect(Unit) {
                val future = ProcessCameraProvider.getInstance(ctx)
                var provider: ProcessCameraProvider? = null
                val imageCapture = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
                future.addListener({
                    try {
                        val p = future.get()
                        provider = p
                        val external = CameraSelector.Builder().requireLensFacing(CameraSelector.LENS_FACING_EXTERNAL).build()
                        val sel = when {
                            p.hasCamera(external) -> external
                            p.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                            p.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                            else -> null
                        }
                        if (sel == null) {
                            status = "SIN CÁMARA DISPONIBLE"
                        } else {
                            val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                            p.unbindAll()
                            p.bindToLifecycle(ctx as LifecycleOwner, sel, preview, imageCapture)
                            status = ""
                            vm.captureAction = { file, done ->
                                imageCapture.takePicture(
                                    ImageCapture.OutputFileOptions.Builder(file).build(),
                                    ContextCompat.getMainExecutor(ctx),
                                    object : ImageCapture.OnImageSavedCallback {
                                        override fun onImageSaved(output: ImageCapture.OutputFileResults) { done(true) }
                                        override fun onError(exc: ImageCaptureException) { done(false) }
                                    }
                                )
                            }
                        }
                    } catch (e: Exception) {
                        status = "ERROR DE CÁMARA"
                    }
                }, ContextCompat.getMainExecutor(ctx))
                onDispose {
                    vm.captureAction = null
                    try { provider?.unbindAll() } catch (e: Exception) { }
                }
            }
            AndroidView({ previewView }, Modifier.fillMaxSize())
            if (status.isNotEmpty()) Text(status, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        } else {
            Text("ACEPTE EL PERMISO DE CÁMARA\n(o conecte un mouse/teclado)", color = Color.White, fontSize = 20.sp,
                fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        }
    }
}
