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

    @Volatile var preset: Preset = Presets.lista.first { !it.grupo }
    @Volatile private var fotoPendiente: Bitmap? = null
    @Volatile private var alCapturar: ((Bitmap) -> Unit)? = null

    private var progOes = 0
    private var progBlur = 0
    private var progMain = 0
    private var progCopy = 0

    private var texCam = 0
    private var texFoto = 0
    private var surfaceTexture: SurfaceTexture? = null
    private val matriz = FloatArray(16)

    private val fuente = Lienzo()
    private val blurA = Lienzo()
    private val blurB = Lienzo()
    private val salida = Lienzo()

    private var anchoVista = 1
    private var altoVista = 1
    private var anchoCam = 0
    private var altoCam = 0
    private var hayFotograma = false

    companion object {
        private const val BLUR_MAX = 420
        private const val BLUR_SIGMA = 0.013f
    }

    @Volatile private var giro = 90

    fun tamanoCamara(w: Int, h: Int) { anchoCam = w; altoCam = h }

    /** Grados que hay que girar la imagen del sensor para verla derecha. */
    fun giroSensor(grados: Int) { giro = ((grados % 360) + 360) % 360 }

    fun capturar(bmp: Bitmap, listo: (Bitmap) -> Unit) {
        fotoPendiente = bmp
        alCapturar = listo
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        progOes = Gl.program(Shaders.VS_OES, Shaders.FS_OES)
        progBlur = Gl.program(Shaders.VS, Shaders.FS_BLUR)
        progMain = Gl.program(Shaders.VS, Shaders.FS_MAIN)
        progCopy = Gl.program(Shaders.VS, Shaders.FS_COPY)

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
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        anchoVista = width.coerceAtLeast(1)
        altoVista = height.coerceAtLeast(1)
    }

    override fun onDrawFrame(gl: GL10?) {
        val pendiente = fotoPendiente
        if (pendiente != null) {
            fotoPendiente = null
            procesaFoto(pendiente)
            return
        }

        val st = surfaceTexture ?: return
        if (hayFotograma) { st.updateTexImage(); st.getTransformMatrix(matriz); hayFotograma = false }
        if (anchoCam == 0) return

        fuente.asegura(anchoVista, altoVista)

        // pasada 1: la camara entra en una textura normal, recortada para cuadrar el encuadre
        fuente.usar()
        GLES20.glUseProgram(progOes)
        Gl.bindQuad(progOes)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(progOes, "u_st"), 1, false, matriz, 0)
        val rad = Math.toRadians(giro.toDouble())
        val co = Math.cos(rad).toFloat(); val si = Math.sin(rad).toFloat()
        GLES20.glUniformMatrix2fv(GLES20.glGetUniformLocation(progOes, "u_rot"), 1, false,
            floatArrayOf(co, si, -si, co), 0)
        val fit = calculaRecorte()
        GLES20.glUniform2f(GLES20.glGetUniformLocation(progOes, "u_fit"), fit[0], fit[1])
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texCam)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(progOes, "u_cam"), 0)
        Gl.dibuja()

        desenfoca(fuente)

        // pasada final: el filtro, directo a la pantalla
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, anchoVista, altoVista)
        aplicaFiltro(fuente.tex, anchoVista, altoVista)
    }

    /** Recorte centrado: la vista y el sensor casi nunca tienen la misma forma. */
    private fun calculaRecorte(): FloatArray {
        val tumbado = giro == 90 || giro == 270
        val arVista = anchoVista.toFloat() / altoVista
        // como se ve el sensor en pantalla, ya contando el giro
        val arCam = if (tumbado) altoCam.toFloat() / anchoCam else anchoCam.toFloat() / altoCam
        val fx: Float; val fy: Float
        if (arCam > arVista) { fx = arVista / arCam; fy = 1f } else { fx = 1f; fy = arCam / arVista }
        // el recorte se aplica ya en ejes de la textura: con 90 grados se intercambian
        return if (tumbado) floatArrayOf(fy, fx) else floatArrayOf(fx, fy)
    }

    private fun desenfoca(origen: Lienzo) {
        val esc = minOf(1f, BLUR_MAX.toFloat() / maxOf(origen.w, origen.h))
        val bw = maxOf(16, (origen.w * esc).toInt())
        val bh = maxOf(16, (origen.h * esc).toInt())
        blurA.asegura(bw, bh)
        blurB.asegura(bw, bh)
        val paso = BLUR_SIGMA / 2f

        GLES20.glUseProgram(progBlur)
        Gl.bindQuad(progBlur)
        val uSrc = GLES20.glGetUniformLocation(progBlur, "u_src")
        val uDir = GLES20.glGetUniformLocation(progBlur, "u_dir")

        blurA.usar()
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, origen.tex)
        GLES20.glUniform1i(uSrc, 0)
        GLES20.glUniform2f(uDir, paso, 0f)
        Gl.dibuja()

        blurB.usar()
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, blurA.tex)
        GLES20.glUniform1i(uSrc, 0)
        GLES20.glUniform2f(uDir, 0f, paso * bw / bh)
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

    /** La foto a resolucion completa pasa por el mismo camino que la vista previa. */
    private fun procesaFoto(bmp: Bitmap) {
        val w = bmp.width
        val h = bmp.height
        fuente.asegura(w, h)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texFoto)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)

        fuente.usar()
        GLES20.glUseProgram(progCopy)
        Gl.bindQuad(progCopy)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texFoto)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(progCopy, "u_src"), 0)
        Gl.dibuja()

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
        bmp.recycle()
        alCapturar?.invoke(resultado)
        alCapturar = null
    }
}
