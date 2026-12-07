package com.darktone.cam

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import java.util.concurrent.Executors

/**
 * Nuestra propia galeria, leida de MediaStore.
 * Al ser una pantalla nuestra conserva la posicion del desplazamiento: se puede
 * entrar y salir de una foto sin volver a bajar hasta donde estabas.
 */
class Galeria(
    private val ctx: Context,
    private val alElegir: (Uri) -> Unit
) : RecyclerView.Adapter<Galeria.Celda>() {

    class Foto(val id: Long, val uri: Uri)
    class Celda(val imagen: ImageView) : RecyclerView.ViewHolder(imagen)

    private val fotos = ArrayList<Foto>()
    private val cache = LruCache<Long, Bitmap>(120)
    private val hilos = Executors.newFixedThreadPool(4)
    private val principal = Handler(Looper.getMainLooper())
    private var lado = 0

    fun carga() {
        fotos.clear()
        val cols = arrayOf(MediaStore.Images.Media._ID)
        try {
            ctx.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cols, null, null,
                MediaStore.Images.Media.DATE_ADDED + " DESC"
            )?.use { c ->
                val ix = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                while (c.moveToNext()) {
                    val id = c.getLong(ix)
                    fotos.add(Foto(id, ContentUris.withAppendedId(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)))
                }
            }
        } catch (e: Exception) { }
        notifyDataSetChanged()
    }

    fun vacia() = fotos.isEmpty()

    override fun getItemCount() = fotos.size

    override fun onCreateViewHolder(padre: ViewGroup, tipo: Int): Celda {
        if (lado == 0) lado = padre.width / 3 - 4
        val iv = ImageView(ctx).apply {
            layoutParams = RecyclerView.LayoutParams(lado, lado)
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(Color.parseColor("#151515"))
        }
        return Celda(iv)
    }

    override fun onBindViewHolder(celda: Celda, pos: Int) {
        val f = fotos[pos]
        celda.imagen.tag = f.id
        celda.imagen.setOnClickListener { alElegir(f.uri) }

        val guardada = cache.get(f.id)
        if (guardada != null) { celda.imagen.setImageBitmap(guardada); return }

        celda.imagen.setImageBitmap(null)
        hilos.execute {
            val b = miniatura(f) ?: return@execute
            cache.put(f.id, b)
            principal.post {
                if (celda.imagen.tag == f.id) celda.imagen.setImageBitmap(b)
            }
        }
    }

    private fun miniatura(f: Foto): Bitmap? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            ctx.contentResolver.loadThumbnail(f.uri, Size(256, 256), null)
        else
            @Suppress("DEPRECATION")
            MediaStore.Images.Thumbnails.getThumbnail(
                ctx.contentResolver, f.id, MediaStore.Images.Thumbnails.MINI_KIND, null)
    } catch (e: Exception) { null }
}
