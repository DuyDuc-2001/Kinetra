package local.kinetra.app.sharing

import local.kinetra.app.tr

import android.content.Context
import android.graphics.*
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import local.kinetra.app.R
import local.kinetra.app.formatDecimal
import local.kinetra.app.formatDuration
import local.kinetra.app.formatPace
import local.kinetra.app.label
import uniffi.kinetra_core.*
import kotlin.math.min

internal data class FrameSize(val width: Int, val height: Int) {
    val aspect get() = width.toFloat() / height
    val key get(): String { var a=width;var b=height;while(b!=0){val r=a%b;a=b;b=r};return "${width/a}:${height/a}" }
}
internal val StoryFrames = listOf(FrameSize(1080,1920),FrameSize(1080,1080),FrameSize(1080,1350),FrameSize(1920,1080))

internal fun clampStory(layout: StoryLayout, frame: FrameSize): StoryLayout {
    val scale = layout.scale.coerceIn(.4,1.8)
    val unit = min(frame.width / 1080.0,frame.height / 1920.0)
    val halfX = ((272 * unit * scale + 8) / frame.width).coerceAtMost(.5)
    val halfY = ((466 * unit * scale + 8) / frame.height).coerceAtMost(.5)
    return layout.copy(centerX = layout.centerX.coerceIn(halfX,1-halfX),centerY = layout.centerY.coerceIn(halfY,1-halfY),scale = scale)
}
internal fun gestureStory(layout: StoryLayout, frame: FrameSize, centroidX: Double, centroidY: Double,
    panX: Double, panY: Double, zoom: Double): StoryLayout {
    val nextScale = (layout.scale * zoom).coerceIn(.4,1.8)
    val ratio = nextScale / layout.scale
    return clampStory(layout.copy(centerX = centroidX + (layout.centerX-centroidX)*ratio + panX,
        centerY = centroidY + (layout.centerY-centroidY)*ratio + panY, scale = nextScale),frame)
}
internal data class RecapTile(val session: ShareSnapshot, val rect: RectF, val centerX: Float, val centerY: Float, val scale: Float)
internal fun recapTiles(sessions: List<ShareSnapshot>, page: Int, scale: Double, positions: List<RecapPosition>): List<RecapTile> {
    val list = sessions.drop(page*12).take(12)
    if (list.isEmpty()) return emptyList()
    val count = list.size
    val columns = if (count<=1) 1 else if (count<=6) 2 else 3
    val rows = (count+columns-1)/columns
    val z = ((if (count<=2) 1.5 else if (count<=6) 1.19 else if (count<=9) 1.0 else .86) * scale.coerceIn(.6,1.35)).toFloat()
    return list.mapIndexed { index, session ->
        val row = index / columns
        val inRow = min(columns,count-row*columns)
        val saved = positions.find { it.sessionId == session.sessionId && it.page == page }
        val x = ((saved?.centerX ?: ((index%columns+.5)/inRow))*1440).toFloat().coerceIn(187*z,1440-187*z)
        val y = ((saved?.centerY ?: ((106+(row+.5)*1560/rows)/1800))*1800).toFloat().coerceIn(110+193*z,1660-193*z)
        RecapTile(session,RectF(x-187*z,y-193*z,x+187*z,y+193*z),x,y,z)
    }
}
internal fun recapOverlaps(tiles: List<RecapTile>): Boolean = tiles.indices.any { i -> (i+1 until tiles.size).any { j -> RectF.intersects(tiles[i].rect,tiles[j].rect) } }

/** All coordinates and paint sizes below match the original HTML's canvas model.
 * The same renderer paints Compose preview, PNG export and the video overlay. */
internal class ShareCanvas(private val context: Context) {
    private val medium = ResourcesCompat.getFont(context,R.font.be_vietnam_pro_500)!!
    private val bold = ResourcesCompat.getFont(context,R.font.be_vietnam_pro_800)!!
    private val wordmark = ContextCompat.getDrawable(context,R.drawable.official_logo)!!
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    fun drawBackground(canvas: Canvas, width: Int, height: Int, image: Bitmap?, dim: Boolean) {
        paint.reset(); paint.isAntiAlias=true
        if (image != null) {
            val scale = maxOf(width.toFloat()/image.width,height.toFloat()/image.height)
            val w = image.width*scale; val h = image.height*scale
            canvas.drawBitmap(image,null,RectF((width-w)/2,(height-h)/2,(width+w)/2,(height+h)/2),paint)
        } else {
            paint.shader = LinearGradient(0f,0f,width.toFloat(),height.toFloat(),intArrayOf(Color.rgb(4,24,84),Color.rgb(17,63,129)),null,Shader.TileMode.CLAMP)
            canvas.drawRect(0f,0f,width.toFloat(),height.toFloat(),paint); paint.shader=null
        }
        if (dim) { paint.color=0x80020C22.toInt(); canvas.drawRect(0f,0f,width.toFloat(),height.toFloat(),paint) }
    }
    fun drawStory(canvas: Canvas, frame: FrameSize, snapshot: ShareSnapshot, layout: StoryLayout) {
        if (!layout.enabled) return
        paint.reset(); paint.isAntiAlias=true
        val p = clampStory(layout,frame)
        val base = min(frame.width/1080f,frame.height/1920f)
        val unit = base*p.scale.toFloat()
        val centerY = (p.centerY*frame.height).toFloat()
        paint.shader=LinearGradient(0f,centerY-750*base,0f,centerY+720*base,intArrayOf(Color.TRANSPARENT,0x70041125,0x70041125,Color.TRANSPARENT),floatArrayOf(0f,.25f,.72f,1f),Shader.TileMode.CLAMP)
        canvas.drawRect(0f,0f,frame.width.toFloat(),frame.height.toFloat(),paint); paint.shader=null
        canvas.save(); canvas.translate((p.centerX*frame.width).toFloat(),centerY); canvas.scale(unit,unit)
        val values=listOf("${formatDecimal(snapshot.distanceM/1000)} km", snapshot.paceSecPerKm?.let { "${formatPace(it)} /km" } ?: "—",formatDuration(snapshot.movingMs))
        listOf(tr(R.string.ui_distance_e2d3b9),"Pace",tr(R.string.ui_time_83cf09)).forEachIndexed { index, label ->
            text(canvas,label,0f,-406f+index*180,40f,false)
            text(canvas,values[index],0f,-314f+index*180,85f,true,500f,true)
        }
        route(canvas,snapshot.route,RectF(-230f,100f,230f,330f),9f,Color.rgb(81,173,255))
        logo(canvas,RectF(-143f,355f,143f,437f))
        canvas.restore()
    }
    fun drawRecap(canvas: Canvas, snapshot: RecapSnapshot, title: String, page: Int, scale: Double, positions: List<RecapPosition>) {
        text(canvas,tr(R.string.ui_workouts_km_f3665a, title, snapshot.sessions.size, formatDecimal(snapshot.distanceM/1000), formatDuration(snapshot.movingMs)),720f,76f,37f,true,1380f)
        recapTiles(snapshot.sessions,page,scale,positions).forEach { tile ->
            canvas.save(); canvas.translate(tile.centerX,tile.centerY); canvas.scale(tile.scale,tile.scale)
            val s=tile.session
            val date=s.localDay.split('-').let { "${it[2]}/${it[1]}" }
            text(canvas,"$date · ${s.sport.label()}",0f,-146f,30f,false,365f)
            text(canvas,"${formatDecimal(s.distanceM/1000)} km",0f,-86f,54f,true,365f)
            text(canvas,s.paceSecPerKm?.let { "${formatPace(it)} /km" } ?: "—",0f,-35f,41f,true,365f)
            text(canvas,formatDuration(s.movingMs),0f,9f,35f,false,365f)
            route(canvas,s.route,RectF(-155f,35f,155f,162f),7f,Color.rgb(101,186,255))
            canvas.restore()
        }
        logo(canvas,RectF(586f,1696f,854f,1779f))
        val pages=(snapshot.sessions.size+11)/12
        if (pages>1) text(canvas,"${page+1}/$pages",1375f,1770f,24f,false,100f)
    }
    fun drawTransparentRoute(canvas: Canvas,snapshot: ShareSnapshot,frame: FrameSize) {
        route(canvas,snapshot.route,RectF(60f,60f,frame.width-60f,frame.height-60f),9f,Color.rgb(81,173,255))
    }
    private fun text(canvas: Canvas,value: String,x: Float,y: Float,size: Float,heavy: Boolean,maxWidth: Float=Float.MAX_VALUE,italic: Boolean=false) {
        paint.reset(); paint.isAntiAlias=true; paint.color=Color.WHITE; paint.textAlign=Paint.Align.CENTER
        paint.typeface=if(heavy) bold else medium; paint.textSize=size
        paint.textSkewX=if(italic) -.18f else 0f
        paint.setShadowLayer(heavy.let { if(it)14f else 9f },0f,4f,0x99000000.toInt())
        val width=paint.measureText(value)
        if(width>maxWidth) paint.textScaleX=maxWidth/width
        canvas.drawText(value,x,y,paint); paint.clearShadowLayer()
    }
    private fun logo(canvas: Canvas,rect: RectF) {
        paint.reset();paint.isAntiAlias=true;paint.color=Color.WHITE
        canvas.drawRoundRect(rect,40f,40f,paint)
        // Preserve the official logo aspect ratio without cropping or tinting.
        val h=rect.height()*.9f; val w=h*wordmark.intrinsicWidth/wordmark.intrinsicHeight
        wordmark.setBounds((rect.centerX()-w/2).toInt(),(rect.centerY()-h/2).toInt(),(rect.centerX()+w/2).toInt(),(rect.centerY()+h/2).toInt())
        wordmark.draw(canvas)
    }
    private fun route(canvas: Canvas,points: List<NormalizedRoutePoint>,rect: RectF,width: Float,color: Int) {
        if(points.size<2) return
        val spanX=(points.maxOf { it.x }-points.minOf { it.x }).coerceAtLeast(.00001)
        val spanY=(points.maxOf { it.y }-points.minOf { it.y }).coerceAtLeast(.00001)
        val unit=min(rect.width()/spanX,rect.height()/spanY)
        val path=Path();var previous: Long?=null
        points.forEach { p ->
            val x=rect.centerX()+((p.x-.5)*unit).toFloat(); val y=rect.centerY()+((p.y-.5)*unit).toFloat()
            if(previous!=p.segment) path.moveTo(x,y) else path.lineTo(x,y)
            previous=p.segment
        }
        paint.reset();paint.isAntiAlias=true;paint.style=Paint.Style.STROKE;paint.strokeWidth=width;paint.color=color;paint.strokeCap=Paint.Cap.ROUND;paint.strokeJoin=Paint.Join.ROUND
        canvas.drawPath(path,paint)
    }
}
