package com.example.data

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.AudioAmber
import com.example.ui.theme.AudioAmberSoft
import com.example.ui.theme.DesignCoral
import com.example.ui.theme.DesignCoralSoft
import com.example.ui.theme.MotionEmerald
import com.example.ui.theme.MotionEmeraldSoft
import com.example.ui.theme.VideoCyan
import com.example.ui.theme.VideoCyanSoft
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class StudioType(
    val id: String,
    val accentColor: Color,
    val softColor: Color,
    val defaultRatio: String,
) {
    VIDEO("video", VideoCyan, VideoCyanSoft, "9:16"),
    MOTION("motion", MotionEmerald, MotionEmeraldSoft, "1:1"),
    DESIGN("design", DesignCoral, DesignCoralSoft, "4:5"),
    AUDIO("audio", AudioAmber, AudioAmberSoft, "Stereo");

    companion object {
        fun fromId(id: String): StudioType = entries.firstOrNull { it.id == id } ?: VIDEO
    }
}

enum class AspectRatioPreset(val label: String, val ratio: Float) {
    PORTRAIT_9_16("9:16", 9f / 16f),
    POST_4_5("4:5", 4f / 5f),
    SQUARE_1_1("1:1", 1f),
    WIDE_16_9("16:9", 16f / 9f);

    companion object {
        fun fromLabel(label: String): AspectRatioPreset =
            entries.firstOrNull { it.label == label } ?: PORTRAIT_9_16
    }
}

enum class ColorGradePreset(
    val label: String,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val tintHex: Long,
) {
    NORMAL("Natural", 0f, 1f, 1f, 0x00000000),
    CINEMATIC("Cinema", -0.04f, 1.22f, 0.88f, 0x2200B8D4),
    VIVID("Vivid", 0.04f, 1.15f, 1.38f, 0x00000000),
    NOIR("Noir", -0.05f, 1.35f, 0f, 0x11000000),
    SUNSET("Sunset", 0.06f, 1.12f, 1.25f, 0x28FF7043),
    CYBER("Cyber", 0.02f, 1.28f, 1.30f, 0x2200E676),
    VINTAGE("Film", 0.03f, 0.92f, 0.72f, 0x26D7A86E);

    companion object {
        fun fromLabel(label: String): ColorGradePreset =
            entries.firstOrNull { it.label == label } ?: NORMAL
    }
}

enum class EasingPreset(val label: String) {
    LINEAR("Linear"),
    EASE_IN("Ease In"),
    EASE_OUT("Ease Out"),
    EASE_IN_OUT("Smooth"),
    BOUNCE("Bounce"),
    ELASTIC("Spring");

    fun transform(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return when (this) {
            LINEAR -> x
            EASE_IN -> x * x * x
            EASE_OUT -> 1f - (1f - x) * (1f - x) * (1f - x)
            EASE_IN_OUT -> if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).let { it * it * it } / 2f
            BOUNCE -> {
                val n1 = 7.5625f
                val d1 = 2.75f
                when {
                    x < 1f / d1 -> n1 * x * x
                    x < 2f / d1 -> {
                        val u = x - 1.5f / d1
                        n1 * u * u + 0.75f
                    }
                    x < 2.5f / d1 -> {
                        val u = x - 2.25f / d1
                        n1 * u * u + 0.9375f
                    }
                    else -> {
                        val u = x - 2.625f / d1
                        n1 * u * u + 0.984375f
                    }
                }
            }
            ELASTIC -> {
                if (x == 0f || x == 1f) x
                else {
                    val p = 0.35f
                    (Math.pow(2.0, (-10.0 * x)) * Math.sin((x - p / 4.0) * (2.0 * Math.PI) / p) + 1.0)
                        .toFloat()
                        .coerceIn(-0.15f, 1.25f)
                }
            }
        }
    }

    companion object {
        fun fromLabel(label: String): EasingPreset =
            entries.firstOrNull { it.label == label } ?: EASE_IN_OUT
    }
}

enum class MotionShapeKind(val label: String) {
    RING("Ring"),
    CIRCLE("Orb"),
    ROUND_RECT("Card"),
    DIAMOND("Diamond"),
    STAR("Star"),
    TEXT("Text");

    companion object {
        fun fromLabel(label: String): MotionShapeKind =
            entries.firstOrNull { it.label == label } ?: RING
    }
}

enum class CanvasElementKind { TEXT, SHAPE, IMAGE }

enum class CanvasShapeKind(val label: String) {
    CIRCLE("Circle"),
    ROUND_RECT("Pill"),
    BADGE("Badge"),
    STAR("Star"),
    LINE("Divider"),
    FRAME("Frame");

    companion object {
        fun fromLabel(label: String): CanvasShapeKind =
            entries.firstOrNull { it.label == label } ?: ROUND_RECT
    }
}

// ---------------------------------------------------------------------------
// Video Cut State
// ---------------------------------------------------------------------------
@Immutable
data class VideoClipItem(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "Clip",
    val durationSec: Float = 3.0f,
    val speed: Float = 1.0f,
    val drawableName: String = "img_tpl_cinematic",
    val mediaUri: String? = null,
    val accentHex: Long = 0xFF00E5FF,
)

@Immutable
data class VideoProjectState(
    val ratioLabel: String = "9:16",
    val clips: List<VideoClipItem> = listOf(
        VideoClipItem(label = "Neon Intro", durationSec = 3.2f, drawableName = "img_tpl_cinematic", accentHex = 0xFF00E5FF),
        VideoClipItem(label = "Pulse Drop", durationSec = 2.8f, drawableName = "img_tpl_motion", accentHex = 0xFF00E676),
        VideoClipItem(label = "Sunset Outro", durationSec = 3.0f, drawableName = "img_tpl_poster", accentHex = 0xFFFF6B6B),
    ),
    val captionText: String = "EDITVERSE REEL",
    val captionColorHex: Long = 0xFFFFFFFF,
    val showCaption: Boolean = true,
    val filterLabel: String = ColorGradePreset.CINEMATIC.label,
    val brightness: Float = 0f,
    val contrast: Float = 1.18f,
    val saturation: Float = 1.05f,
    val audioTrackName: String = "Midnight Lo-Fi Beat",
    val audioVolume: Float = 0.85f,
    val audioMuted: Boolean = false,
) {
    val totalDurationSec: Float
        get() = clips.sumOf { (it.durationSec / it.speed.coerceAtLeast(0.25f)).toDouble() }.toFloat().coerceAtLeast(1f)
}

// ---------------------------------------------------------------------------
// Motion FX State
// ---------------------------------------------------------------------------
@Immutable
data class MotionKeyframe(
    val id: String = UUID.randomUUID().toString(),
    val timeSec: Float,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
)

@Immutable
data class MotionLayer(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val kind: MotionShapeKind,
    val text: String = "FX",
    val colorHex: Long = 0xFF00E676,
    val strokeWidth: Float = 8f,
    val glowIntensity: Float = 0.65f,
    val easingLabel: String = EasingPreset.EASE_IN_OUT.label,
    val keyframes: List<MotionKeyframe>,
)

@Immutable
data class MotionProjectState(
    val durationSec: Float = 4.0f,
    val bgHex: Long = 0xFF0B0D12,
    val showGrid: Boolean = true,
    val layers: List<MotionLayer> = listOf(
        MotionLayer(
            name = "Prism Ring",
            kind = MotionShapeKind.RING,
            colorHex = 0xFF00E676,
            strokeWidth = 10f,
            glowIntensity = 0.8f,
            easingLabel = EasingPreset.ELASTIC.label,
            keyframes = listOf(
                MotionKeyframe(timeSec = 0f, offsetX = 0f, offsetY = 0f, scale = 0.55f, rotationDeg = 0f, opacity = 0.4f),
                MotionKeyframe(timeSec = 2f, offsetX = 0f, offsetY = -0.05f, scale = 1.25f, rotationDeg = 180f, opacity = 1f),
                MotionKeyframe(timeSec = 4f, offsetX = 0f, offsetY = 0f, scale = 0.55f, rotationDeg = 360f, opacity = 0.4f),
            ),
        ),
        MotionLayer(
            name = "Core Title",
            kind = MotionShapeKind.TEXT,
            text = "PULSE",
            colorHex = 0xFFF4F7FC,
            strokeWidth = 2f,
            glowIntensity = 0.5f,
            easingLabel = EasingPreset.EASE_OUT.label,
            keyframes = listOf(
                MotionKeyframe(timeSec = 0f, offsetX = 0f, offsetY = 0.14f, scale = 0.85f, rotationDeg = -6f, opacity = 0.25f),
                MotionKeyframe(timeSec = 1.6f, offsetX = 0f, offsetY = 0f, scale = 1.08f, rotationDeg = 0f, opacity = 1f),
                MotionKeyframe(timeSec = 4f, offsetX = 0f, offsetY = -0.08f, scale = 0.92f, rotationDeg = 4f, opacity = 0.7f),
            ),
        ),
        MotionLayer(
            name = "Orbit Diamond",
            kind = MotionShapeKind.DIAMOND,
            colorHex = 0xFF00E5FF,
            strokeWidth = 6f,
            glowIntensity = 0.7f,
            easingLabel = EasingPreset.BOUNCE.label,
            keyframes = listOf(
                MotionKeyframe(timeSec = 0f, offsetX = -0.26f, offsetY = -0.18f, scale = 0.6f, rotationDeg = 0f, opacity = 0.8f),
                MotionKeyframe(timeSec = 2f, offsetX = 0.26f, offsetY = 0.18f, scale = 1.0f, rotationDeg = 135f, opacity = 1f),
                MotionKeyframe(timeSec = 4f, offsetX = -0.26f, offsetY = -0.18f, scale = 0.6f, rotationDeg = 270f, opacity = 0.8f),
            ),
        ),
    ),
)

// ---------------------------------------------------------------------------
// Design Canvas State
// ---------------------------------------------------------------------------
@Immutable
data class CanvasElement(
    val id: String = UUID.randomUUID().toString(),
    val kind: CanvasElementKind,
    val label: String,
    val text: String = "",
    val shapeKind: CanvasShapeKind = CanvasShapeKind.ROUND_RECT,
    val imageUri: String? = null,
    val drawableName: String? = null,
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val colorHex: Long = 0xFFFFFFFF,
    val bgHex: Long = 0x00000000,
    val fontSizeSp: Float = 26f,
    val bold: Boolean = true,
    val locked: Boolean = false,
)

@Immutable
data class CanvasProjectState(
    val ratioLabel: String = "4:5",
    val bgStartHex: Long = 0xFF1F2247,
    val bgEndHex: Long = 0xFFE86A58,
    val useArtworkBg: Boolean = true,
    val bgDrawableName: String = "img_tpl_poster",
    val elements: List<CanvasElement> = listOf(
        CanvasElement(
            kind = CanvasElementKind.SHAPE,
            label = "Accent Badge",
            shapeKind = CanvasShapeKind.BADGE,
            xFraction = 0.5f,
            yFraction = 0.2f,
            scale = 1.0f,
            colorHex = 0xFFFFB300,
        ),
        CanvasElement(
            kind = CanvasElementKind.TEXT,
            label = "Headline",
            text = "SUMMER\nFESTIVAL",
            xFraction = 0.5f,
            yFraction = 0.45f,
            scale = 1.15f,
            colorHex = 0xFFFFFFFF,
            fontSizeSp = 36f,
            bold = true,
        ),
        CanvasElement(
            kind = CanvasElementKind.TEXT,
            label = "Subtitle Pill",
            text = "LIVE NIGHT • 8 PM",
            xFraction = 0.5f,
            yFraction = 0.72f,
            scale = 0.9f,
            colorHex = 0xFF0B0D12,
            bgHex = 0xFFFFB300,
            fontSizeSp = 15f,
            bold = true,
        ),
    ),
)

// ---------------------------------------------------------------------------
// Audio Pro State
// ---------------------------------------------------------------------------
@Immutable
data class AudioChannel(
    val id: String,
    val name: String,
    val role: String,
    val colorHex: Long,
    val volume: Float = 0.8f,
    val pan: Float = 0f,
    val muted: Boolean = false,
    val solo: Boolean = false,
)

@Immutable
data class AudioProjectState(
    val bpm: Int = 112,
    val pitchSemitones: Int = 0,
    val reverb: Float = 0.32f,
    val delay: Float = 0.24f,
    val masterGain: Float = 0.88f,
    val loopEnabled: Boolean = true,
    val eqPresetName: String = "Studio Punch",
    val eqBandsDb: List<Float> = listOf(3.0f, 1.5f, -0.5f, 2.0f, 3.5f),
    val importedTrackName: String? = null,
    val importedTrackUri: String? = null,
    val channels: List<AudioChannel> = listOf(
        AudioChannel("ch_drums", "Beat", "Drums", 0xFFFFB300, volume = 0.88f, pan = 0f),
        AudioChannel("ch_bass", "Sub Bass", "Low End", 0xFFFF6B6B, volume = 0.78f, pan = -0.05f),
        AudioChannel("ch_synth", "Warm Pad", "Chords", 0xFF00E5FF, volume = 0.66f, pan = 0.15f),
        AudioChannel("ch_fx", "Air Spark", "Texture", 0xFF00E676, volume = 0.55f, pan = -0.2f),
    ),
)

// ---------------------------------------------------------------------------
// Templates Catalog
// ---------------------------------------------------------------------------
@Immutable
data class TemplateItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val studioType: StudioType,
    val metaLabel: String,
    val drawableRes: Int?,
    val payloadJson: String,
)

object StudioCatalog {
    fun drawableResByName(name: String?): Int = when (name) {
        "img_studio_hero" -> R.drawable.img_studio_hero
        "img_tpl_cinematic" -> R.drawable.img_tpl_cinematic
        "img_tpl_motion" -> R.drawable.img_tpl_motion
        "img_tpl_poster" -> R.drawable.img_tpl_poster
        else -> R.drawable.img_tpl_cinematic
    }

    val eqPresets: Map<String, List<Float>> = linkedMapOf(
        "Flat" to listOf(0f, 0f, 0f, 0f, 0f),
        "Bass Boost" to listOf(6.5f, 3.5f, 0f, 0.5f, 1.0f),
        "Vocal Air" to listOf(-2.0f, 0f, 3.5f, 4.5f, 3.0f),
        "Studio Punch" to listOf(3.0f, 1.5f, -0.5f, 2.0f, 3.5f),
        "Lo-Fi Warm" to listOf(4.0f, 2.5f, 1.0f, -2.5f, -5.0f),
    )

    val templates: List<TemplateItem> by lazy {
        listOf(
            TemplateItem(
                id = "tpl_neon_reel",
                title = "Tokyo Rain Reel",
                subtitle = "Teal & coral cinematic color grade with punchy cuts",
                studioType = StudioType.VIDEO,
                metaLabel = "9:16 • 9.0s",
                drawableRes = R.drawable.img_tpl_cinematic,
                payloadJson = StudioJson.encodeVideo(
                    VideoProjectState(
                        ratioLabel = "9:16",
                        captionText = "NIGHT DRIVE 2026",
                        filterLabel = ColorGradePreset.CINEMATIC.label,
                    ),
                ),
            ),
            TemplateItem(
                id = "tpl_kinetic_rings",
                title = "Emerald Pulse Loop",
                subtitle = "Elastic torus keyframe animation with glowing orbit",
                studioType = StudioType.MOTION,
                metaLabel = "1:1 • 4.0s Loop",
                drawableRes = R.drawable.img_tpl_motion,
                payloadJson = StudioJson.encodeMotion(MotionProjectState()),
            ),
            TemplateItem(
                id = "tpl_sunset_poster",
                title = "Coral Wave Poster",
                subtitle = "Editorial layered sunset canvas ready for export",
                studioType = StudioType.DESIGN,
                metaLabel = "4:5 • Print PNG",
                drawableRes = R.drawable.img_tpl_poster,
                payloadJson = StudioJson.encodeCanvas(CanvasProjectState()),
            ),
            TemplateItem(
                id = "tpl_lofi_master",
                title = "Midnight Lo-Fi Mix",
                subtitle = "4-channel beat synth with 5-band warm EQ master",
                studioType = StudioType.AUDIO,
                metaLabel = "112 BPM • 5-Band EQ",
                drawableRes = null, // Rendered with live animated amber VU canvas
                payloadJson = StudioJson.encodeAudio(
                    AudioProjectState(
                        bpm = 104,
                        eqPresetName = "Lo-Fi Warm",
                        eqBandsDb = eqPresets["Lo-Fi Warm"] ?: listOf(0f, 0f, 0f, 0f, 0f),
                    ),
                ),
            ),
            TemplateItem(
                id = "tpl_cyber_trailer",
                title = "Cyber Cut Promo",
                subtitle = "High-contrast 16:9 widescreen edit with vivid tint",
                studioType = StudioType.VIDEO,
                metaLabel = "16:9 • 6.5s",
                drawableRes = R.drawable.img_studio_hero,
                payloadJson = StudioJson.encodeVideo(
                    VideoProjectState(
                        ratioLabel = "16:9",
                        captionText = "NEW DROP",
                        filterLabel = ColorGradePreset.CYBER.label,
                        clips = listOf(
                            VideoClipItem(label = "Prism Open", durationSec = 2.5f, speed = 1.0f, drawableName = "img_studio_hero", accentHex = 0xFF00E5FF),
                            VideoClipItem(label = "Ring Burst", durationSec = 2.0f, speed = 1.25f, drawableName = "img_tpl_motion", accentHex = 0xFF00E676),
                            VideoClipItem(label = "City Tag", durationSec = 2.0f, speed = 1.0f, drawableName = "img_tpl_cinematic", accentHex = 0xFFFF6B6B),
                        ),
                    ),
                ),
            ),
            TemplateItem(
                id = "tpl_thumbnail_bold",
                title = "Creator Thumbnail",
                subtitle = "Bold 16:9 headline layout with crisp contrast pill",
                studioType = StudioType.DESIGN,
                metaLabel = "16:9 • YouTube HD",
                drawableRes = R.drawable.img_studio_hero,
                payloadJson = StudioJson.encodeCanvas(
                    CanvasProjectState(
                        ratioLabel = "16:9",
                        useArtworkBg = true,
                        bgDrawableName = "img_studio_hero",
                        bgStartHex = 0xFF0B0D12,
                        bgEndHex = 0xFF0D2B36,
                        elements = listOf(
                            CanvasElement(
                                kind = CanvasElementKind.TEXT,
                                label = "Main Hook",
                                text = "EDIT LIKE\nA PRO",
                                xFraction = 0.34f,
                                yFraction = 0.44f,
                                scale = 1.1f,
                                colorHex = 0xFFFFFFFF,
                                fontSizeSp = 38f,
                            ),
                            CanvasElement(
                                kind = CanvasElementKind.TEXT,
                                label = "Tag Pill",
                                text = "MOBILE STUDIO 4K",
                                xFraction = 0.34f,
                                yFraction = 0.78f,
                                scale = 0.85f,
                                colorHex = 0xFF0B0D12,
                                bgHex = 0xFF00E5FF,
                                fontSizeSp = 13f,
                            ),
                        ),
                    ),
                ),
            ),
        )
    }
}

// ---------------------------------------------------------------------------
// Zero-reflection org.json Serialization for Room Storage
// ---------------------------------------------------------------------------
object StudioJson {
    fun defaultPayloadFor(type: StudioType): String = when (type) {
        StudioType.VIDEO -> encodeVideo(VideoProjectState())
        StudioType.MOTION -> encodeMotion(MotionProjectState())
        StudioType.DESIGN -> encodeCanvas(CanvasProjectState())
        StudioType.AUDIO -> encodeAudio(AudioProjectState())
    }

    fun encodeVideo(state: VideoProjectState): String = JSONObject().apply {
        put("ratioLabel", state.ratioLabel)
        put("captionText", state.captionText)
        put("captionColorHex", state.captionColorHex)
        put("showCaption", state.showCaption)
        put("filterLabel", state.filterLabel)
        put("brightness", state.brightness.toDouble())
        put("contrast", state.contrast.toDouble())
        put("saturation", state.saturation.toDouble())
        put("audioTrackName", state.audioTrackName)
        put("audioVolume", state.audioVolume.toDouble())
        put("audioMuted", state.audioMuted)
        put("clips", JSONArray().apply {
            state.clips.forEach { clip ->
                put(JSONObject().apply {
                    put("id", clip.id)
                    put("label", clip.label)
                    put("durationSec", clip.durationSec.toDouble())
                    put("speed", clip.speed.toDouble())
                    put("drawableName", clip.drawableName)
                    put("mediaUri", clip.mediaUri ?: JSONObject.NULL)
                    put("accentHex", clip.accentHex)
                })
            }
        })
    }.toString()

    fun decodeVideo(json: String): VideoProjectState = runCatching {
        val obj = JSONObject(json)
        val clipsArr = obj.optJSONArray("clips") ?: JSONArray()
        val clips = buildList {
            for (i in 0 until clipsArr.length()) {
                val c = clipsArr.getJSONObject(i)
                add(
                    VideoClipItem(
                        id = c.optString("id", UUID.randomUUID().toString()),
                        label = c.optString("label", "Clip"),
                        durationSec = c.optDouble("durationSec", 3.0).toFloat(),
                        speed = c.optDouble("speed", 1.0).toFloat(),
                        drawableName = c.optString("drawableName", "img_tpl_cinematic"),
                        mediaUri = if (c.isNull("mediaUri")) null else c.optString("mediaUri"),
                        accentHex = c.optLong("accentHex", 0xFF00E5FF),
                    ),
                )
            }
        }
        VideoProjectState(
            ratioLabel = obj.optString("ratioLabel", "9:16"),
            clips = clips.ifEmpty { VideoProjectState().clips },
            captionText = obj.optString("captionText", "EDITVERSE REEL"),
            captionColorHex = obj.optLong("captionColorHex", 0xFFFFFFFF),
            showCaption = obj.optBoolean("showCaption", true),
            filterLabel = obj.optString("filterLabel", ColorGradePreset.CINEMATIC.label),
            brightness = obj.optDouble("brightness", 0.0).toFloat(),
            contrast = obj.optDouble("contrast", 1.15).toFloat(),
            saturation = obj.optDouble("saturation", 1.05).toFloat(),
            audioTrackName = obj.optString("audioTrackName", "Midnight Lo-Fi Beat"),
            audioVolume = obj.optDouble("audioVolume", 0.85).toFloat(),
            audioMuted = obj.optBoolean("audioMuted", false),
        )
    }.getOrDefault(VideoProjectState())

    fun encodeMotion(state: MotionProjectState): String = JSONObject().apply {
        put("durationSec", state.durationSec.toDouble())
        put("bgHex", state.bgHex)
        put("showGrid", state.showGrid)
        put("layers", JSONArray().apply {
            state.layers.forEach { layer ->
                put(JSONObject().apply {
                    put("id", layer.id)
                    put("name", layer.name)
                    put("kind", layer.kind.label)
                    put("text", layer.text)
                    put("colorHex", layer.colorHex)
                    put("strokeWidth", layer.strokeWidth.toDouble())
                    put("glowIntensity", layer.glowIntensity.toDouble())
                    put("easingLabel", layer.easingLabel)
                    put("keyframes", JSONArray().apply {
                        layer.keyframes.forEach { kf ->
                            put(JSONObject().apply {
                                put("id", kf.id)
                                put("timeSec", kf.timeSec.toDouble())
                                put("offsetX", kf.offsetX.toDouble())
                                put("offsetY", kf.offsetY.toDouble())
                                put("scale", kf.scale.toDouble())
                                put("rotationDeg", kf.rotationDeg.toDouble())
                                put("opacity", kf.opacity.toDouble())
                            })
                        }
                    })
                })
            }
        })
    }.toString()

    fun decodeMotion(json: String): MotionProjectState = runCatching {
        val obj = JSONObject(json)
        val layersArr = obj.optJSONArray("layers") ?: JSONArray()
        val layers = buildList {
            for (i in 0 until layersArr.length()) {
                val l = layersArr.getJSONObject(i)
                val kfArr = l.optJSONArray("keyframes") ?: JSONArray()
                val kfs = buildList {
                    for (j in 0 until kfArr.length()) {
                        val k = kfArr.getJSONObject(j)
                        add(
                            MotionKeyframe(
                                id = k.optString("id", UUID.randomUUID().toString()),
                                timeSec = k.optDouble("timeSec", 0.0).toFloat(),
                                offsetX = k.optDouble("offsetX", 0.0).toFloat(),
                                offsetY = k.optDouble("offsetY", 0.0).toFloat(),
                                scale = k.optDouble("scale", 1.0).toFloat(),
                                rotationDeg = k.optDouble("rotationDeg", 0.0).toFloat(),
                                opacity = k.optDouble("opacity", 1.0).toFloat(),
                            ),
                        )
                    }
                }
                add(
                    MotionLayer(
                        id = l.optString("id", UUID.randomUUID().toString()),
                        name = l.optString("name", "Layer"),
                        kind = MotionShapeKind.fromLabel(l.optString("kind", "Ring")),
                        text = l.optString("text", "FX"),
                        colorHex = l.optLong("colorHex", 0xFF00E676),
                        strokeWidth = l.optDouble("strokeWidth", 8.0).toFloat(),
                        glowIntensity = l.optDouble("glowIntensity", 0.65).toFloat(),
                        easingLabel = l.optString("easingLabel", EasingPreset.EASE_IN_OUT.label),
                        keyframes = kfs.sortedBy { it.timeSec },
                    ),
                )
            }
        }
        MotionProjectState(
            durationSec = obj.optDouble("durationSec", 4.0).toFloat(),
            bgHex = obj.optLong("bgHex", 0xFF0B0D12),
            showGrid = obj.optBoolean("showGrid", true),
            layers = layers.ifEmpty { MotionProjectState().layers },
        )
    }.getOrDefault(MotionProjectState())

    fun encodeCanvas(state: CanvasProjectState): String = JSONObject().apply {
        put("ratioLabel", state.ratioLabel)
        put("bgStartHex", state.bgStartHex)
        put("bgEndHex", state.bgEndHex)
        put("useArtworkBg", state.useArtworkBg)
        put("bgDrawableName", state.bgDrawableName)
        put("elements", JSONArray().apply {
            state.elements.forEach { el ->
                put(JSONObject().apply {
                    put("id", el.id)
                    put("kind", el.kind.name)
                    put("label", el.label)
                    put("text", el.text)
                    put("shapeKind", el.shapeKind.label)
                    put("imageUri", el.imageUri ?: JSONObject.NULL)
                    put("drawableName", el.drawableName ?: JSONObject.NULL)
                    put("xFraction", el.xFraction.toDouble())
                    put("yFraction", el.yFraction.toDouble())
                    put("scale", el.scale.toDouble())
                    put("rotationDeg", el.rotationDeg.toDouble())
                    put("colorHex", el.colorHex)
                    put("bgHex", el.bgHex)
                    put("fontSizeSp", el.fontSizeSp.toDouble())
                    put("bold", el.bold)
                    put("locked", el.locked)
                })
            }
        })
    }.toString()

    fun decodeCanvas(json: String): CanvasProjectState = runCatching {
        val obj = JSONObject(json)
        val arr = obj.optJSONArray("elements") ?: JSONArray()
        val elements = buildList {
            for (i in 0 until arr.length()) {
                val e = arr.getJSONObject(i)
                add(
                    CanvasElement(
                        id = e.optString("id", UUID.randomUUID().toString()),
                        kind = runCatching { CanvasElementKind.valueOf(e.optString("kind", "TEXT")) }
                            .getOrDefault(CanvasElementKind.TEXT),
                        label = e.optString("label", "Element"),
                        text = e.optString("text", ""),
                        shapeKind = CanvasShapeKind.fromLabel(e.optString("shapeKind", "Pill")),
                        imageUri = if (e.isNull("imageUri")) null else e.optString("imageUri"),
                        drawableName = if (e.isNull("drawableName")) null else e.optString("drawableName"),
                        xFraction = e.optDouble("xFraction", 0.5).toFloat(),
                        yFraction = e.optDouble("yFraction", 0.5).toFloat(),
                        scale = e.optDouble("scale", 1.0).toFloat(),
                        rotationDeg = e.optDouble("rotationDeg", 0.0).toFloat(),
                        colorHex = e.optLong("colorHex", 0xFFFFFFFF),
                        bgHex = e.optLong("bgHex", 0x00000000),
                        fontSizeSp = e.optDouble("fontSizeSp", 24.0).toFloat(),
                        bold = e.optBoolean("bold", true),
                        locked = e.optBoolean("locked", false),
                    ),
                )
            }
        }
        CanvasProjectState(
            ratioLabel = obj.optString("ratioLabel", "4:5"),
            bgStartHex = obj.optLong("bgStartHex", 0xFF1F2247),
            bgEndHex = obj.optLong("bgEndHex", 0xFFE86A58),
            useArtworkBg = obj.optBoolean("useArtworkBg", true),
            bgDrawableName = obj.optString("bgDrawableName", "img_tpl_poster"),
            elements = elements,
        )
    }.getOrDefault(CanvasProjectState())

    fun encodeAudio(state: AudioProjectState): String = JSONObject().apply {
        put("bpm", state.bpm)
        put("pitchSemitones", state.pitchSemitones)
        put("reverb", state.reverb.toDouble())
        put("delay", state.delay.toDouble())
        put("masterGain", state.masterGain.toDouble())
        put("loopEnabled", state.loopEnabled)
        put("eqPresetName", state.eqPresetName)
        put("importedTrackName", state.importedTrackName ?: JSONObject.NULL)
        put("importedTrackUri", state.importedTrackUri ?: JSONObject.NULL)
        put("eqBandsDb", JSONArray().apply { state.eqBandsDb.forEach { put(it.toDouble()) } })
        put("channels", JSONArray().apply {
            state.channels.forEach { ch ->
                put(JSONObject().apply {
                    put("id", ch.id)
                    put("name", ch.name)
                    put("role", ch.role)
                    put("colorHex", ch.colorHex)
                    put("volume", ch.volume.toDouble())
                    put("pan", ch.pan.toDouble())
                    put("muted", ch.muted)
                    put("solo", ch.solo)
                })
            }
        })
    }.toString()

    fun decodeAudio(json: String): AudioProjectState = runCatching {
        val obj = JSONObject(json)
        val eqArr = obj.optJSONArray("eqBandsDb") ?: JSONArray()
        val bands = buildList {
            for (i in 0 until eqArr.length()) add(eqArr.optDouble(i, 0.0).toFloat())
        }.take(5).let { if (it.size == 5) it else AudioProjectState().eqBandsDb }

        val chArr = obj.optJSONArray("channels") ?: JSONArray()
        val channels = buildList {
            for (i in 0 until chArr.length()) {
                val c = chArr.getJSONObject(i)
                add(
                    AudioChannel(
                        id = c.optString("id", "ch_$i"),
                        name = c.optString("name", "Track ${i + 1}"),
                        role = c.optString("role", "Stem"),
                        colorHex = c.optLong("colorHex", 0xFFFFB300),
                        volume = c.optDouble("volume", 0.8).toFloat(),
                        pan = c.optDouble("pan", 0.0).toFloat(),
                        muted = c.optBoolean("muted", false),
                        solo = c.optBoolean("solo", false),
                    ),
                )
            }
        }
        AudioProjectState(
            bpm = obj.optInt("bpm", 112),
            pitchSemitones = obj.optInt("pitchSemitones", 0),
            reverb = obj.optDouble("reverb", 0.32).toFloat(),
            delay = obj.optDouble("delay", 0.24).toFloat(),
            masterGain = obj.optDouble("masterGain", 0.88).toFloat(),
            loopEnabled = obj.optBoolean("loopEnabled", true),
            eqPresetName = obj.optString("eqPresetName", "Studio Punch"),
            eqBandsDb = bands,
            importedTrackName = if (obj.isNull("importedTrackName")) null else obj.optString("importedTrackName"),
            importedTrackUri = if (obj.isNull("importedTrackUri")) null else obj.optString("importedTrackUri"),
            channels = channels.ifEmpty { AudioProjectState().channels },
        )
    }.getOrDefault(AudioProjectState())
}
