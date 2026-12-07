package com.darktone.cam

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.drawable.GradientDrawable
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.view.Gravity
import android.view.Surface
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import java.nio.ByteBuffer
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var vista: GLSurfaceView
    private lateinit var render: Renderer
    private lateinit var tira: LinearLayout
    private var captura: ImageCapture? = null
    private val ejecutor = Executors.newSingleThreadExecutor()
    private val ACC = Color.parseColor("#D9CDB8")

    private val pedirPermiso = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedido ->
        if (concedido) arrancaCamara()
        else aviso("Sin permiso de cámara no puedo mostrar nada.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        render = Renderer { st -> runOnUiThread { conectaCamara(st) } }
        vista = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(render)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }

        val raiz = FrameLayout(this)
        raiz.setBackgroundColor(Color.BLACK)
        raiz.addView(vista, FrameLayout.LayoutParams(-1, -1))
        raiz.addView(construyeControles())
        setContentView(raiz)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED) arrancaCamara()
        else pedirPermiso.launch(Manifest.permission.CAMERA)
    }

    // ---------------- interfaz ----------------

    private fun construyeControles(): View {
        val abajo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(28))
        }

        tira = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(12), 0, dp(12), 0) }
        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(tira)
        }
        Presets.lista.forEachIndexed { i, p -> tira.addView(chip(p, i)) }

        val obturador = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.WHITE)
                setStroke(dp(4), Color.parseColor("#55FFFFFF"))
            }
            setOnClickListener { dispara() }
        }
        val fila = FrameLayout(this).apply { setPadding(0, dp(14), 0, 0) }
        fila.addView(obturador, FrameLayout.LayoutParams(dp(72), dp(72), Gravity.CENTER))

        abajo.addView(scroll)
        abajo.addView(fila)

        return FrameLayout(this).apply {
            addView(abajo, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        }
    }

    private fun chip(p: Preset, i: Int): View {
        if (p.grupo) return TextView(this).apply {
            text = p.nombre
            setTextColor(Color.parseColor("#6A6A6A"))
            textSize = 10f
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), 0, dp(6), 0)
        }
        return TextView(this).apply {
            text = p.nombre
            textSize = 12f
            setPadding(dp(15), dp(9), dp(15), dp(9))
            tag = i
            pintaChip(this, i == 1)
            setOnClickListener {
                render.preset = p
                for (k in 0 until tira.childCount) {
                    val v = tira.getChildAt(k)
                    if (v.tag is Int) pintaChip(v as TextView, v === this)
                }
            }
        }
    }

    private fun pintaChip(v: TextView, activo: Boolean) {
        v.setTextColor(if (activo) Color.parseColor("#111111") else Color.parseColor("#E6E6E6"))
        v.background = GradientDrawable().apply {
            cornerRadius = dp(30).toFloat()
            setColor(if (activo) ACC else Color.parseColor("#22FFFFFF"))
        }
        val lp = LinearLayout.LayoutParams(-2, -2)
        lp.marginEnd = dp(8)
        v.layoutParams = lp
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun aviso(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()

    // ---------------- camara ----------------

    private var superficie: android.graphics.SurfaceTexture? = null

    private fun conectaCamara(st: android.graphics.SurfaceTexture) {
        superficie = st
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED) arrancaCamara()
    }

    private fun arrancaCamara() {
        val st = superficie ?: return
        val futuro = ProcessCameraProvider.getInstance(this)
        futuro.addListener({
            val proveedor = futuro.get()
            val preview = Preview.Builder()
                .setTargetRotation(Surface.ROTATION_0)
                .build()

            preview.setSurfaceProvider { peticion ->
                val tam = peticion.resolution
                render.tamanoCamara(tam.width, tam.height)
                st.setDefaultBufferSize(tam.width, tam.height)
                peticion.provideSurface(Surface(st), ejecutor) { }
            }

            captura = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .build()

            try {
                proveedor.unbindAll()
                val camara = proveedor.bindToLifecycle(
                    this, CameraSelector.DEFAULT_BACK_CAMERA, preview, captura
                )
                render.giroSensor(camara.cameraInfo.sensorRotationDegrees)
            } catch (e: Exception) {
                Log.e("DarkTone", "no pude abrir la camara", e)
                aviso("No pude abrir la cámara.")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    // ---------------- disparo ----------------

    private fun dispara() {
        val ic = captura ?: return
        aviso("Procesando…")
        ic.takePicture(ejecutor, object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(imagen: ImageProxy) {
                try {
                    val bytes = aBytes(imagen.planes[0].buffer)
                    val giro = imagen.imageInfo.rotationDegrees
                    imagen.close()
                    var bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        ?: return
                    if (giro != 0) {
                        val m = Matrix(); m.postRotate(giro.toFloat())
                        bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
                    }
                    vista.queueEvent {
                        render.capturar(bmp) { resultado ->
                            runOnUiThread { guarda(resultado) }
                        }
                    }
                } catch (e: Exception) {
                    Log.e("DarkTone", "fallo al capturar", e)
                    runOnUiThread { aviso("Fallo al capturar.") }
                }
            }

            override fun onError(e: ImageCaptureException) {
                Log.e("DarkTone", "error de captura", e)
                runOnUiThread { aviso("Error de captura.") }
            }
        })
    }

    private fun aBytes(b: ByteBuffer): ByteArray {
        b.rewind(); val a = ByteArray(b.remaining()); b.get(a); return a
    }

    private fun guarda(bmp: Bitmap) {
        val nombre = "darktone_${System.currentTimeMillis()}.jpg"
        val datos = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, nombre)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/DarkTone")
        }
        val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, datos)
        if (uri == null) { aviso("No pude guardar."); return }
        contentResolver.openOutputStream(uri)?.use { salida ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 97, salida)
        }
        bmp.recycle()
        aviso("Guardada en Pictures/DarkTone")
    }

    override fun onResume() { super.onResume(); vista.onResume() }
    override fun onPause() { vista.onPause(); super.onPause() }
}
