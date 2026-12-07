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
import android.view.MotionEvent
import android.view.OrientationEventListener
import android.view.Surface
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.widget.PopupMenu
import androidx.activity.OnBackPressedCallback
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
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
    private lateinit var btnCategoria: TextView
    private lateinit var tiraPresets: LinearLayout
    private var catActual = 0
    private val chipsPreset = ArrayList<TextView>()
    private lateinit var barraVivo: View
    private lateinit var barraFoto: View

    private var captura: ImageCapture? = null
    private var camara: Camera? = null
    private var lenteFrontal = false
    private var desdeGaleria = false
    private lateinit var vistaGaleria: View
    private lateinit var listaGaleria: RecyclerView
    private lateinit var galeria: Galeria
    private var btnDescartar: TextView? = null
    private var btnGuardar: TextView? = null
    private var linterna = false
    private var rotacionFoto = Surface.ROTATION_0
    private var btnLinterna: TextView? = null
    private val girables = ArrayList<View>()
    private var superficie: SurfaceTexture? = null
    private val ejecutor = Executors.newSingleThreadExecutor()
    private val ACC = Color.parseColor("#D9CDB8")
    private val ajustes by lazy { getSharedPreferences("darktone", MODE_PRIVATE) }

    private val pedirPermiso = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { ok -> if (ok) arrancaCamara() else aviso("Sin permiso de cámara no puedo mostrar nada.") }

    private val abrirGaleria = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> uri?.let { cargaDeGaleria(it) } }

    private val permisoFotos = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { ok ->
        if (ok) muestraGaleria()
        else abrirGaleria.launch("image/*")   // sin permiso, al selector del sistema
    }

    private fun permisoLectura() =
        if (Build.VERSION.SDK_INT >= 33) "android.permission.READ_MEDIA_IMAGES"
        else Manifest.permission.READ_EXTERNAL_STORAGE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        render = Renderer { st -> runOnUiThread { superficie = st; arrancaCamara() } }
        render.giroExtra = ajustes.getInt("giro", 0)
        render.espejo = ajustes.getBoolean("espejo", false)
        ajustes.getString("preset", null)?.let { guardado ->
            Presets.lista.firstOrNull { it.nombre == guardado && !it.grupo }?.let { render.preset = it }
        }
        vista = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(render)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            preserveEGLContextOnPause = true
        }

        val raiz = FrameLayout(this)
        raiz.setBackgroundColor(Color.BLACK)
        raiz.addView(vista, FrameLayout.LayoutParams(-1, -1))
        vista.setOnTouchListener { _, ev ->
            if (ev.action == MotionEvent.ACTION_UP) enfocaEn(ev.x, ev.y)
            true
        }
        raiz.addView(barraSuperior())
        raiz.addView(zonaInferior())
        raiz.addView(construyeGaleria(), FrameLayout.LayoutParams(-1, -1))
        setContentView(raiz)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED) arrancaCamara()
        else pedirPermiso.launch(Manifest.permission.CAMERA)

        /* Atras: de la foto se vuelve a la galeria, no a la camara. */
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    galeriaVisible() -> ocultaGaleria()
                    render.modo != Renderer.MODO_VIVO -> {
                        val volvia = desdeGaleria
                        vuelveAVivo()
                        if (volvia) muestraGaleria()
                    }
                    else -> { isEnabled = false; onBackPressedDispatcher.onBackPressed() }
                }
            }
        })
    }

    /**
     * El acelerometro no dice como esta guardada la imagen, pero si como sostienes
     * el movil. Sirve para etiquetar la foto cuando disparas en horizontal.
     */
    private val detectorGiro by lazy {
        object : OrientationEventListener(this) {
            override fun onOrientationChanged(grados: Int) {
                if (grados == ORIENTATION_UNKNOWN) return
                val r = when (grados) {
                    in 45..134 -> Surface.ROTATION_270
                    in 135..224 -> Surface.ROTATION_180
                    in 225..314 -> Surface.ROTATION_90
                    else -> Surface.ROTATION_0
                }
                if (r != rotacionFoto) {
                    rotacionFoto = r
                    captura?.targetRotation = r
                    giraIconos(r)
                }
            }
        }
    }

    /** Los botones no se mueven de sitio, solo giran, como en cualquier camara. */
    private fun giraIconos(r: Int) {
        val a = when (r) {
            Surface.ROTATION_90 -> -90f
            Surface.ROTATION_180 -> 180f
            Surface.ROTATION_270 -> 90f
            else -> 0f
        }
        girables.forEach { it.animate().rotation(a).setDuration(220).start() }
    }

    // ---------------- interfaz ----------------

    private fun barraSuperior(): View {
        val fila = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(dp(12), dp(40), dp(12), 0)
        }
        fila.addView(redondo("⇄") {
            lenteFrontal = !lenteFrontal
            linterna = false
            arrancaCamara()
            aviso(if (lenteFrontal) "Cámara frontal" else "Cámara trasera")
        })
        val flash = redondo("⚡") {
            linterna = !linterna
            try { camara?.cameraControl?.enableTorch(linterna) } catch (e: Exception) {}
            btnLinterna?.setTextColor(if (linterna) ACC else Color.WHITE)
        }
        btnLinterna = flash
        fila.addView(flash)
        fila.addView(redondo("⟳") {
            render.giroExtra = (render.giroExtra + 90) % 360
            ajustes.edit().putInt("giro", render.giroExtra).apply()
            aviso(render.estado())
        })
        fila.addView(redondo("⇋") {
            render.espejo = !render.espejo
            ajustes.edit().putBoolean("espejo", render.espejo).apply()
            aviso(render.estado())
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
            addView(etiquetaBoton("Galería") { pideGaleria() },
                FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_VERTICAL or Gravity.START)
                    .also { it.marginStart = dp(18) })
        }

        btnDescartar = etiquetaBoton("Descartar") { val v = desdeGaleria; vuelveAVivo(); if (v) muestraGaleria() }
        btnGuardar = botonPrincipal("Guardar") { guardaFoto() }
        barraFoto = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            addView(btnDescartar)
            addView(btnGuardar)
        }

        col.addView(filaFiltros(), LinearLayout.LayoutParams(-1, -2))
        col.addView(barraVivo, LinearLayout.LayoutParams(-1, -2))
        col.addView(barraFoto, LinearLayout.LayoutParams(-1, -2))

        return FrameLayout(this).apply {
            addView(col, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        }
    }

    // ---------------- galeria propia ----------------

    private fun construyeGaleria(): View {
        galeria = Galeria(this) { uri -> ocultaGaleria(); cargaDeGaleria(uri) }
        listaGaleria = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(this@MainActivity, 3)
            adapter = galeria
            setHasFixedSize(true)
        }

        val cabecera = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(40), dp(10), dp(10))
            setBackgroundColor(Color.parseColor("#0C0C0C"))
            addView(TextView(this@MainActivity).apply {
                text = "Galería"
                textSize = 15f
                setTextColor(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
            addView(TextView(this@MainActivity).apply {
                text = "✕"
                textSize = 17f
                setTextColor(Color.parseColor("#999999"))
                setPadding(dp(14), dp(6), dp(10), dp(6))
                setOnClickListener { ocultaGaleria() }
            })
        }

        val caja = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#070707"))
            visibility = View.GONE
            addView(cabecera, LinearLayout.LayoutParams(-1, -2))
            addView(listaGaleria, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        vistaGaleria = caja
        return caja
    }

    private fun pideGaleria() {
        if (ContextCompat.checkSelfPermission(this, permisoLectura())
            == PackageManager.PERMISSION_GRANTED) muestraGaleria()
        else permisoFotos.launch(permisoLectura())
    }

    /** Al volver, la rejilla sigue donde estaba: nunca se destruye, solo se oculta. */
    private fun muestraGaleria() {
        if (galeria.vacia()) galeria.carga()
        vistaGaleria.visibility = View.VISIBLE
    }

    private fun ocultaGaleria() { vistaGaleria.visibility = View.GONE }
    private fun galeriaVisible() = vistaGaleria.visibility == View.VISIBLE

    // ---------------- fila de filtros ----------------

    /** Categoria fija a la izquierda, sus presets desplazandose a la derecha. */
    private fun filaFiltros(): View {
        btnCategoria = TextView(this).apply {
            textSize = 10f
            letterSpacing = 0.08f
            setTextColor(ACC)
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(9), dp(11), dp(9))
            // contorno en vez de relleno: asi no se confunde con el filtro activo
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#1C1C1C"))
                setStroke(dp(1), Color.parseColor("#6ED9CDB8"))
            }
            setOnClickListener { menuCategorias(this) }
        }

        // una linea fina deja claro donde acaba el selector y empiezan los filtros
        val divisor = View(this).apply {
            setBackgroundColor(Color.parseColor("#3A3A3A"))
            layoutParams = LinearLayout.LayoutParams(dp(1), dp(22)).also {
                it.marginStart = dp(10); it.marginEnd = dp(2)
            }
        }

        tiraPresets = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(8), 0, dp(12), 0)
        }
        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(tiraPresets)
        }

        val fila = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), 0, 0, dp(12))
            addView(btnCategoria)
            addView(divisor)
            addView(scroll, LinearLayout.LayoutParams(0, -2, 1f))
        }

        val i = Presets.categorias.indexOfFirst { c -> c.presets.any { it.nombre == render.preset.nombre } }
        if (i >= 0) catActual = i
        llenaTira()
        return fila
    }

    private fun menuCategorias(ancla: View) {
        val menu = PopupMenu(this, ancla)
        Presets.categorias.forEachIndexed { i, c ->
            val n = c.presets.size
            menu.menu.add(0, i, i, "${c.nombre}   ($n)")
        }
        // marca la categoria en la que estas, para no perderte en el menu
        menu.menu.setGroupCheckable(0, true, true)
        menu.menu.findItem(catActual)?.isChecked = true
        menu.setOnMenuItemClickListener { item ->
            catActual = item.itemId
            llenaTira()
            true
        }
        menu.show()
    }

    private fun llenaTira() {
        val cat = Presets.categorias[catActual]
        btnCategoria.text = cat.nombre.uppercase() + "  ▾"
        tiraPresets.removeAllViews()
        chipsPreset.clear()
        cat.presets.forEach { preset ->
            val chip = TextView(this).apply {
                text = preset.nombre
                textSize = 12f
                setPadding(dp(15), dp(9), dp(15), dp(9))
                setOnClickListener { eligePreset(preset) }
                val lp = LinearLayout.LayoutParams(-2, -2); lp.marginEnd = dp(8)
                layoutParams = lp
            }
            chipsPreset.add(chip)
            tiraPresets.addView(chip)
        }
        pintaTira()
    }

    private fun pintaTira() {
        val actual = render.preset.nombre
        chipsPreset.forEach { v ->
            val on = v.text == actual
            v.setTextColor(if (on) Color.parseColor("#111111") else Color.parseColor("#E6E6E6"))
            v.background = GradientDrawable().apply {
                cornerRadius = dp(30).toFloat()
                setColor(if (on) ACC else Color.parseColor("#22FFFFFF"))
            }
            v.setTypeface(null, if (on) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        }
    }

    private fun eligePreset(p: Preset) {
        render.preset = p
        ajustes.edit().putString("preset", p.nombre).apply()
        pintaTira()
    }

    private fun redondo(texto: String, alPulsar: () -> Unit): TextView = TextView(this).apply {
        girables.add(this)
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

    private fun etiquetaBoton(texto: String, alPulsar: () -> Unit): TextView = TextView(this).apply {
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

    private fun botonPrincipal(texto: String, alPulsar: () -> Unit): TextView = TextView(this).apply {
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
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .setTargetRotation(rotacionFoto)
                .build()
            val lente = if (lenteFrontal) CameraSelector.DEFAULT_FRONT_CAMERA
                        else CameraSelector.DEFAULT_BACK_CAMERA
            try {
                proveedor.unbindAll()
                val c = proveedor.bindToLifecycle(this, lente, preview, captura)
                camara = c
                render.giroSensor(c.cameraInfo.sensorRotationDegrees)
                btnLinterna?.visibility = if (c.cameraInfo.hasFlashUnit()) View.VISIBLE else View.GONE
            } catch (e: Exception) {
                Log.e("DarkTone", "no pude abrir la camara", e)
                aviso("No pude abrir la cámara.")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    /**
     * Tocar la vista previa para enfocar ahi. El sensor esta montado girado 90 grados,
     * asi que el punto de la pantalla hay que pasarlo a sus ejes antes de enviarlo.
     */
    private fun enfocaEn(x: Float, y: Float) {
        val c = camara ?: return
        if (render.modo != Renderer.MODO_VIVO) return
        val fabrica = SurfaceOrientedMeteringPointFactory(1f, 1f)
        val nx = (y / vista.height).coerceIn(0f, 1f)
        val ny = (1f - x / vista.width).coerceIn(0f, 1f)
        try {
            c.cameraControl.startFocusAndMetering(
                FocusMeteringAction.Builder(fabrica.createPoint(nx, ny)).build())
            marcaEnfoque(x, y)
        } catch (e: Exception) { }
    }

    private fun marcaEnfoque(x: Float, y: Float) {
        val raiz = (findViewById<View>(android.R.id.content) as ViewGroup).getChildAt(0) as FrameLayout
        val anillo = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setStroke(dp(2), ACC)
            }
        }
        val lado = dp(66)
        val lp = FrameLayout.LayoutParams(lado, lado)
        lp.leftMargin = (x - lado / 2).toInt()
        lp.topMargin = (y - lado / 2).toInt()
        raiz.addView(anillo, lp)
        anillo.alpha = 0f
        anillo.animate().alpha(1f).setDuration(120).withEndAction {
            anillo.animate().alpha(0f).setStartDelay(500).setDuration(300)
                .withEndAction { raiz.removeView(anillo) }.start()
        }.start()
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
            entraEnRevision(bmp, deGaleria = true)
        } catch (e: Exception) {
            Log.e("DarkTone", "galeria", e); aviso("No pude abrir esa imagen.")
        }
    }

    private fun entraEnRevision(completa: Bitmap, deGaleria: Boolean = false) {
        desdeGaleria = deGaleria
        btnGuardar?.text = if (deGaleria) "Guardar copia" else "Guardar"
        btnDescartar?.text = if (deGaleria) "Cerrar" else "Descartar"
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
        val v = desdeGaleria
        vuelveAVivo()
        if (v) muestraGaleria()
    }

    override fun onResume() {
        super.onResume(); vista.onResume()
        if (detectorGiro.canDetectOrientation()) detectorGiro.enable()
    }

    override fun onPause() {
        detectorGiro.disable()
        try { camara?.cameraControl?.enableTorch(false) } catch (e: Exception) {}
        linterna = false
        vista.onPause(); super.onPause()
    }
}
