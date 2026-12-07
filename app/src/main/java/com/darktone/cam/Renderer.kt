package com.darktone.cam

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class Renderer(
    private val alTenerSuperficie: (SurfaceTexture) -> Unit
) : GLSurfaceView.Renderer {

    companion object {
        const val MODO_VIVO = 0
        const val MODO_FOTO = 1
        private const val BLUR_MAX = 420
        private const val BLUR_SIGMA = 0.013f
    }

    @Volatile var preset: Preset =
        Presets.lista.firstOrNull { it.nombre == "Orgánico" } ?: Presets.lista.first { !it.grupo }
    @Volatile var modo = MODO_VIVO; private set

    /** Giro del sensor mas el ajuste manual del usuario. */
    @Volatile private var giroSensor = 90
    @Volatile var giroExtra = 0
    @Volatile var espejo = false
    @Volatile var frontal = false   // la camara de delante se muestra en espejo, como un espejo real
    fun estado() = "Giro ${giroTotal()}°" + if (espejo) " · espejo" else ""

    private var progOes = 0; private var progBlur = 0
    private var progMain = 0; private var progCopy = 0; private var progBlit = 0

    private var texCam = 0; private var texFoto = 0
    private var surfaceTexture: SurfaceTexture? = null
    private val matriz = FloatArray(16)

    private val fuente = Lienzo(); private val blurA = Lienzo()
    private val blurB = Lienzo(); private val salida = Lienzo()

    private var anchoVista = 1; private var altoVista = 1
    private var anchoCam = 0; private var altoCam = 0
    private var hayFotograma = false

    // modo foto
    @Volatile private var fotoVista: Bitmap? = null     // version reducida, para la pantalla
    @Volatile private var fotoCompleta: Bitmap? = null  // original, para guardar
    @Volatile private var subirFoto = false
    @Volatile private var peticionGuardar: ((Bitmap) -> Unit)? = null
    private var anchoFoto = 1; private var altoFoto = 1

    fun tamanoCamara(w: Int, h: Int) { anchoCam = w; altoCam = h }
    fun giroSensor(grados: Int) { giroSensor = ((grados % 360) + 360) % 360 }
    /* La matriz de la SurfaceTexture ya gira la imagen: aqui solo va el ajuste del usuario. */
    private fun giroTotal() = ((giroExtra % 360) + 360) % 360

    fun mostrarFoto(vistaPrevia: Bitmap, completa: Bitmap) {
        fotoVista?.recycle()
        fotoVista = vistaPrevia
        fotoCompleta = completa
        anchoFoto = vistaPrevia.width; altoFoto = vistaPrevia.height
        subirFoto = true
        modo = MODO_FOTO
    }

    fun volverAVivo() {
        fotoVista?.recycle(); fotoVista = null
        fotoCompleta?.recycle(); fotoCompleta = null
        modo = MODO_VIVO
    }

    fun guardar(listo: (Bitmap) -> Unit) { peticionGuardar = listo }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        progOes  = Gl.program(Shaders.VS_OES,  Shaders.FS_OES)
        progBlur = Gl.program(Shaders.VS,      Shaders.FS_BLUR)
        progMain = Gl.program(Shaders.VS,      Shaders.FS_MAIN)
        progCopy = Gl.program(Shaders.VS,      Shaders.FS_COPY)
        progBlit = Gl.program(Shaders.VS_BLIT, Shaders.FS_COPY)

        val t = IntArray(1)
        GLES20.glGenTextures(1, t, 0)
        texCam = t[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texCam)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        val st = SurfaceTexture(texCam)
        surfaceTexture = st
        st.setOnFrameAvailableListener { hayFotograma = true }
        alTenerSuperficie(st)

        texFoto = Gl.nuevaTextura()

        /* Al volver a la app el contexto puede haberse recreado: los lienzos y la
           textura de la foto son de antes y hay que rehacerlos, o la pantalla sale negra. */
        fuente.olvida(); blurA.olvida(); blurB.olvida(); salida.olvida()
        if (fotoVista != null) subirFoto = true
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        anchoVista = width.coerceAtLeast(1)
        altoVista = height.coerceAtLeast(1)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        if (modo == MODO_FOTO) { dibujaFoto(); return }
        dibujaCamara()
    }

    // ---------------- camara en vivo ----------------

    private fun dibujaCamara() {
        val st = surfaceTexture ?: return
        if (hayFotograma) { st.updateTexImage(); st.getTransformMatrix(matriz); hayFotograma = false }
        if (anchoCam == 0) return

        fuente.asegura(anchoVista, altoVista)
        fuente.usar()
        GLES20.glUseProgram(progOes)
        Gl.bindQuad(progOes)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(progOes, "u_st"), 1, false, matriz, 0)

        val g = giroTotal()
        val rad = Math.toRadians(g.toDouble())
        var co = Math.cos(rad).toFloat(); val si = Math.sin(rad).toFloat()
        val mx = if (espejo != frontal) -1f else 1f
        GLES20.glUniformMatrix2fv(GLES20.glGetUniformLocation(progOes, "u_rot"), 1, false,
            floatArrayOf(co * mx, si * mx, -si, co), 0)

        val fit = calculaRecorte(g)
        GLES20.glUniform2f(GLES20.glGetUniformLocation(progOes, "u_fit"), fit[0], fit[1])
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texCam)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(progOes, "u_cam"), 0)
        Gl.dibuja()

        desenfoca(fuente)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, anchoVista, altoVista)
        aplicaFiltro(fuente.tex, anchoVista, altoVista)
    }

    /**
     * El recorte para llenar la pantalla sin deformar.
     * La matriz de la camara puede intercambiar los ejes por su cuenta, asi que en vez
     * de suponerlo se lee de la propia matriz: si el termino cruzado pesa mas que el
     * directo, esa matriz esta girando 90 grados.
     */
    private fun calculaRecorte(g: Int): FloatArray {
        val stCruza = Math.abs(matriz[0]) < Math.abs(matriz[1])
        val yoCruzo = (g == 90 || g == 270)
        val cruzado = stCruza != yoCruzo          // o exclusivo

        val arVista = anchoVista.toFloat() / altoVista
        val arBuffer = anchoCam.toFloat() / altoCam
        // que proporcion necesita la pantalla, expresada en los ejes del sensor
        val arNecesaria = if (cruzado) 1f / arVista else arVista

        val fu: Float; val fv: Float
        if (arBuffer > arNecesaria) { fu = arNecesaria / arBuffer; fv = 1f }
        else { fu = 1f; fv = arBuffer / arNecesaria }

        // el recorte se aplica antes de la matriz: si ella cruza, hay que darselo al reves
        return if (stCruza) floatArrayOf(fv, fu) else floatArrayOf(fu, fv)
    }

    // ---------------- foto en revision ----------------

    private fun dibujaFoto() {
        val bmp = fotoVista ?: return
        if (subirFoto) {
            subirFoto = false
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texFoto)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        }

        val guardar = peticionGuardar
        if (guardar != null) { peticionGuardar = null; procesaCompleta(guardar); return }

        val w = anchoFoto; val h = altoFoto
        fuente.asegura(w, h)
        copiaA(fuente, texFoto)
        desenfoca(fuente)
        salida.asegura(w, h)
        salida.usar()
        aplicaFiltro(fuente.tex, w, h)

        // a pantalla, entero y sin deformar
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, anchoVista, altoVista)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        val arFoto = w.toFloat() / h
        val arVista = anchoVista.toFloat() / altoVista
        val sx: Float; val sy: Float
        if (arFoto > arVista) { sx = 1f; sy = arVista / arFoto } else { sx = arFoto / arVista; sy = 1f }

        GLES20.glUseProgram(progBlit)
        Gl.bindQuad(progBlit)
        GLES20.glUniform2f(GLES20.glGetUniformLocation(progBlit, "u_escala"), sx, sy)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(progBlit, "u_flip"), 1f)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, salida.tex)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(progBlit, "u_src"), 0)
        Gl.dibuja()
    }

    private fun copiaA(destino: Lienzo, tex: Int) {
        destino.usar()
        GLES20.glUseProgram(progCopy)
        Gl.bindQuad(progCopy)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(progCopy, "u_src"), 0)
        Gl.dibuja()
    }

    /** Al guardar, el filtro se vuelve a aplicar sobre la foto a tamano real. */
    private fun procesaCompleta(listo: (Bitmap) -> Unit) {
        val bmp = fotoCompleta ?: return
        val w = bmp.width; val h = bmp.height

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texFoto)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)

        fuente.asegura(w, h)
        copiaA(fuente, texFoto)
        desenfoca(fuente)
        salida.asegura(w, h)
        salida.usar()
        aplicaFiltro(fuente.tex, w, h)

        val buf = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
        GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buf)
        buf.rewind()
        val resultado = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        resultado.copyPixelsFromBuffer(buf)

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        subirFoto = true   // la textura quedo con la version grande
        listo(resultado)
    }

    // ---------------- comun ----------------

    private fun desenfoca(origen: Lienzo) {
        val esc = minOf(1f, BLUR_MAX.toFloat() / maxOf(origen.w, origen.h))
        val bw = maxOf(16, (origen.w * esc).toInt())
        val bh = maxOf(16, (origen.h * esc).toInt())
        blurA.asegura(bw, bh); blurB.asegura(bw, bh)
        val paso = BLUR_SIGMA / 2f

        GLES20.glUseProgram(progBlur)
        Gl.bindQuad(progBlur)
        val uSrc = GLES20.glGetUniformLocation(progBlur, "u_src")
        val uDir = GLES20.glGetUniformLocation(progBlur, "u_dir")

        blurA.usar()
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, origen.tex)
        GLES20.glUniform1i(uSrc, 0); GLES20.glUniform2f(uDir, paso, 0f)
        Gl.dibuja()

        blurB.usar()
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, blurA.tex)
        GLES20.glUniform1i(uSrc, 0); GLES20.glUniform2f(uDir, 0f, paso * bw / bh)
        Gl.dibuja()
    }

    private fun u(n: String) = GLES20.glGetUniformLocation(progMain, n)

    private fun aplicaFiltro(texOrigen: Int, w: Int, h: Int) {
        val p = preset
        GLES20.glUseProgram(progMain)
        Gl.bindQuad(progMain)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texOrigen)
        GLES20.glUniform1i(u("u_tex"), 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, blurB.tex)
        GLES20.glUniform1i(u("u_blur"), 1)

        GLES20.glUniform2f(u("u_texel"), 1f / w, 1f / h)
        GLES20.glUniform1f(u("u_exposure"), p.exposure)
        GLES20.glUniform1f(u("u_contrast"), p.contrast)
        GLES20.glUniform1f(u("u_highlights"), p.highlights)
        GLES20.glUniform1f(u("u_shadows"), p.shadows)
        GLES20.glUniform1f(u("u_whites"), p.whites)
        GLES20.glUniform1f(u("u_blacks"), p.blacks)
        GLES20.glUniform1f(u("u_temp"), p.temp)
        GLES20.glUniform1f(u("u_tint"), p.tint)
        GLES20.glUniform1f(u("u_sat"), p.sat)
        GLES20.glUniform1f(u("u_vib"), p.vib)
        GLES20.glUniform1f(u("u_fade"), p.fade)
        GLES20.glUniform1f(u("u_vignette"), p.vignette)
        GLES20.glUniform1f(u("u_grain"), p.grain)
        GLES20.glUniform1f(u("u_sharp"), p.sharp)
        GLES20.glUniform1f(u("u_clarity"), p.clarity)
        GLES20.glUniform1f(u("u_denoise"), p.denoise)
        GLES20.glUniform1f(u("u_hdr"), p.hdr)
        GLES20.glUniform1f(u("u_roll"), p.roll)
        GLES20.glUniform1f(u("u_gamut"), p.gamut)
        GLES20.glUniform1f(u("u_bloom"), p.bloom)
        GLES20.glUniform1f(u("u_mist"), p.mist)
        GLES20.glUniform1f(u("u_ca"), p.ca)
        GLES20.glUniform1f(u("u_dof"), p.dof)
        GLES20.glUniform1f(u("u_seed"), (Math.random() * 50).toFloat())
        GLES20.glUniform3f(u("u_shTint"), p.shR, p.shG, p.shB)
        GLES20.glUniform3f(u("u_hlTint"), p.hlR, p.hlG, p.hlB)
        Gl.dibuja()
    }
}
