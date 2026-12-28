package local.kinetra.app.sharing

import org.json.JSONArray
import org.json.JSONObject
import uniffi.kinetra_core.RecapPosition
import uniffi.kinetra_core.StoryLayout

internal data class ExportSpec(
    val kind: String,
    val mediaIds: List<String> = emptyList(),
    val sessionId: String = "",
    val frame: FrameSize = StoryFrames.first(),
    val layout: StoryLayout = StoryLayout(true,.5,660.0/1920.0,1.0),
    val hideEndpoints: Boolean = true,
    val fromDay: String = "",
    val toDay: String = "",
    val sessionIds: List<String> = emptyList(),
    val title: String = "",
    val page: Int = 0,
    val scale: Double = 1.0,
    val positions: List<RecapPosition> = emptyList(),
    val backgroundMedia: String? = null,
    val backgroundToken: String? = null,
) {
    fun json(): JSONObject = JSONObject().put("kind",kind).put("media",JSONArray(mediaIds)).put("session",sessionId)
        .put("width",frame.width).put("height",frame.height)
        .put("layout",JSONObject().put("enabled",layout.enabled).put("x",layout.centerX).put("y",layout.centerY).put("scale",layout.scale))
        .put("hide",hideEndpoints).put("from",fromDay).put("to",toDay).put("sessions",JSONArray(sessionIds)).put("title",title)
        .put("page",page).put("scale",scale)
        .put("positions",JSONArray(positions.map { JSONObject().put("id",it.sessionId).put("page",it.page).put("x",it.centerX).put("y",it.centerY) }))
        .put("backgroundMedia",backgroundMedia).put("backgroundToken",backgroundToken)
    companion object {
        fun parse(json: JSONObject): ExportSpec {
            fun strings(key: String) = json.optJSONArray(key)?.let { array -> List(array.length()) { array.getString(it) } } ?: emptyList()
            val layout = json.getJSONObject("layout")
            val positions = json.optJSONArray("positions")?.let { array -> List(array.length()) { index -> array.getJSONObject(index).let {
                RecapPosition(it.getString("id"),it.getInt("page"),it.getDouble("x"),it.getDouble("y"))
            } } } ?: emptyList()
            val spec=ExportSpec(json.getString("kind"),strings("media"),json.optString("session"),FrameSize(json.getInt("width"),json.getInt("height")),
                StoryLayout(layout.getBoolean("enabled"),layout.getDouble("x"),layout.getDouble("y"),layout.getDouble("scale")),json.getBoolean("hide"),
                json.optString("from"),json.optString("to"),strings("sessions"),json.optString("title"),json.optInt("page"),json.optDouble("scale",1.0),positions,
                json.optString("backgroundMedia").takeIf { it.isNotEmpty() && it!="null" },json.optString("backgroundToken").takeIf { it.isNotEmpty() && it!="null" })
            require(spec.kind in setOf("originals","story","recap","card","route"))
            require(spec.frame.width in 100..4096 && spec.frame.height in 100..4096 && spec.frame.width.toLong()*spec.frame.height<=8_500_000)
            require(spec.mediaIds.size<=200 && spec.sessionIds.size<=2000 && spec.positions.size<=2000 && spec.title.length<=180)
            require(spec.scale.isFinite() && spec.scale in .6..1.35 && spec.page>= -1)
            require(listOf(spec.layout.centerX,spec.layout.centerY,spec.layout.scale).all { it.isFinite() })
            require(spec.layout.centerX in 0.0..1.0 && spec.layout.centerY in 0.0..1.0 && spec.layout.scale in .4..1.8)
            return spec
        }
    }
}
