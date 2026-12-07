package com.darktone.cam

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.graphics.drawable.GradientDrawable
import android.net.Uri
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
    private lateinit var barraVivo: View
    private lateinit var barraFoto: View

    private var captura: ImageCapture? = null
    private var superficie: SurfaceTexture? = null
    private val ejecutor = Executors.newSingleThreadExecutor()
    private val ACC = Color.parseColor("#D9CDB8")

    private val pedirPermiso = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { ok -> if (ok) arrancaCamara() else aviso("Sin permiso de cámara no puedo mostrar nada.") }

    private val abrirGaleria = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> uri?.let { cargaDeGaleria(it) } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        render = Renderer { st -> runOnUiThread { superficie = st; arrancaCamara() } }
        vista = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(render)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }

        val raiz = FrameLayout(this)
        raiz.setBackgroundColor(Color.BLACK)
        raiz.addView(vista, FrameLayout.LayoutParams(-1, -1))
        raiz.addView(barraSuperior())
        raiz.addView(zonaInferior())
        setContentView(raiz)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED) arrancaCamara()
        else pedirPermiso.launch(Manifest.permission.CAMERA)
    }

    // ---------------- interfaz ----------------

    private fun barraSuperior(): View {
        val fila = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(dp(12), dp(40), dp(12), 0)
        }
        fila.addView(redondo("⟳") {
            render.giroExtra = (render.giroExtra + 90) % 360
            aviso("Giro ${(render.giroExtra)}°")
        })
        fila.addView(redondo("⇋") {
            render.espejo = !render.espejo
            aviso(if (render.espejo) "Espejo activado" else "Espejo quitado")
        })
        return FrameLayout(this).apply {
            addView(fila, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        }
    }

    private fun zonaInferior(): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(26))
        }

        tira = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(12), 0, dp(12), dp(10))
        }
        Presets.lista.forEachIndexed { i, p -> tira.addView(chip(p, i)) }
        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(tira)
        }

        // fila de la camara: galeria | obturador
        val obturador = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.WHITE)
                setStroke(dp(4), Color.parseColor("#55FFFFFF"))
            }
            setOnClickListener { dispara() }
        }
        barraVivo = FrameLayout(this).apply {
            addView(obturador, FrameLayout.LayoutParams(dp(72), dp(72), Gravity.CENTER))
            addView(etiquetaBoton("Galería") { abrirGaleria.launch("image/*") },
                FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_VERTICAL or Gravity.START).also {
                    it.marginStart = dp(24)
                })
        }

        // fila de revision: descartar | guardar
        barraFoto = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            addView(etiquetaBoton("Descartar") { vuelveAVivo() })
            addView(botonPrincipal("Guardar") { guardaFoto() })
        }

        col.addView(scroll)
        col.addView(barraVivo, LinearLayout.LayoutParams(-1, -2))
        col.addView(barraFoto, LinearLayout.LayoutParams(-1, -2))

        return FrameLayout(this).apply {
            addView(col, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        }
    }

    private fun redondo(texto: String, alPulsar: () -> Unit) = TextView(this).apply {
        text = texto
        textSize = 16f
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#33000000"))
        }
        val lp = LinearLayout.LayoutParams(dp(42), dp(42))
        lp.marginStart = dp(8)
        layoutParams = lp
        setOnClickListener { alPulsar() }
    }

    private fun etiquetaBoton(texto: String, alPulsar: () -> Unit) = TextView(this).apply {
        text = texto
        textSize = 13f
        setTextColor(Color.parseColor("#CCCCCC"))
        setPadding(dp(20), dp(12), dp(20), dp(12))
        background = GradientDrawable().apply {
            cornerRadius = dp(30).toFloat()
            setColor(Color.parseColor("#22FFFFFF"))
        }
        setOnClickListener { alPulsar() }
    }

    private fun botonPrincipal(texto: String, alPulsar: () -> Unit) = TextView(this).apply {
        text = texto
        textSize = 14f
        setTextColor(Color.parseColor("#111111"))
        setPadding(dp(28), dp(13), dp(28), dp(13))
        background = GradientDrawable().apply {
            cornerRadius = dp(30).toFloat()
            setColor(ACC)
        }
        val lp = LinearLayout.LayoutParams(-2, -2)
        lp.marginStart = dp(12)
        layoutParams = lp
        setOnClickListener { alPulsar() }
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
    private fun aviso(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    // ---------------- camara ----------------

    private fun arrancaCamara() {
        val st = superficie ?: return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED) return

        val futuro = ProcessCameraProvider.getInstance(this)
        futuro.addListener({
            val proveedor = futuro.get()
            val preview = Preview.Builder().setTargetRotation(Surface.ROTATION_0).build()
            preview.setSurfaceProvider { peticion ->
                val tam = peticion.resolution
                render.tamanoCamara(tam.width, tam.height)
                st.setDefaultBufferSize(tam.width, tam.height)
                peticion.provideSurface(Surface(st), ejecutor) { }
            }
            captura = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build()
            try {
                proveedor.unbindAll()
                val camara = proveedor.bindToLifecycle(
                    this, CameraSelector.DEFAULT_BACK_CAMERA, preview, captura)
                render.giroSensor(camara.cameraInfo.sensorRotationDegrees)
            } catch (e: Exception) {
                Log.e("DarkTone", "no pude abrir la camara", e)
                aviso("No pude abrir la cámara.")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    // ---------------- disparo y revision ----------------

    private fun dispara() {
        val ic = captura ?: return
        ic.takePicture(ejecutor, object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(imagen: ImageProxy) {
                try {
                    val bytes = aBytes(imagen.planes[0].buffer)
                    val giro = imagen.imageInfo.rotationDegrees
                    imagen.close()
                    var bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return
                    if (giro != 0) {
                        val m = Matrix(); m.postRotate(giro.toFloat())
                        bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
                    }
                    runOnUiThread { entraEnRevision(bmp) }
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

    private fun cargaDeGaleria(uri: Uri) {
        try {
            val bmp = contentResolver.openInputStream(uri).use {
                BitmapFactory.decodeStream(it)
            } ?: return aviso("No pude abrir esa imagen.")
            entraEnRevision(bmp)
        } catch (e: Exception) {
            Log.e("DarkTone", "galeria", e); aviso("No pude abrir esa imagen.")
        }
    }

    private fun entraEnRevision(completa: Bitmap) {
        val maxLado = 1400
        val esc = minOf(1f, maxLado.toFloat() / maxOf(completa.width, completa.height))
        val previa = if (esc < 1f)
            Bitmap.createScaledBitmap(completa,
                (completa.width * esc).toInt(), (completa.height * esc).toInt(), true)
        else completa.copy(Bitmap.Config.ARGB_8888, false)

        vista.queueEvent { render.mostrarFoto(previa, completa) }
        barraVivo.visibility = View.GONE
        barraFoto.visibility = View.VISIBLE
    }

    private fun vuelveAVivo() {
        vista.queueEvent { render.volverAVivo() }
        barraFoto.visibility = View.GONE
        barraVivo.visibility = View.VISIBLE
    }

    private fun guardaFoto() {
        aviso("Guardando…")
        vista.queueEvent {
            render.guardar { resultado -> runOnUiThread { escribe(resultado) } }
        }
    }

    private fun aBytes(b: ByteBuffer): ByteArray {
        b.rewind(); val a = ByteArray(b.remaining()); b.get(a); return a
    }

    private fun escribe(bmp: Bitmap) {
        val nombre = "darktone_${System.currentTimeMillis()}.jpg"
        val datos = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, nombre)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/DarkTone")
        }
        val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, datos)
        if (uri == null) { aviso("No pude guardar."); return }
        contentResolver.openOutputStream(uri)?.use { s ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 97, s)
        }
        bmp.recycle()
        aviso("Guardada en Pictures/DarkTone")
        vuelveAVivo()
    }

    override fun onResume() { super.onResume(); vista.onResume() }
    override fun onPause() { vista.onPause(); super.onPause() }
}
