package com.kkc.sheettracker.data.mixservice

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.kkc.sheettracker.data.cnc.CncMachine
import java.io.IOException
import java.io.ByteArrayInputStream
import java.util.Base64
import java.util.concurrent.TimeUnit
import java.util.zip.InflaterInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

internal data class XilogPoint(val x: Float, val y: Float)

internal data class XilogPathStyle(val light: Int, val dark: Int, val through: Boolean)

internal sealed interface XilogShape {
    val style: XilogPathStyle?
    data class Line(val from: XilogPoint, val to: XilogPoint, override val style: XilogPathStyle?) : XilogShape
    data class Arc(val from: XilogPoint, val center: XilogPoint, val sweep: Float, override val style: XilogPathStyle?) : XilogShape
    data class Bore(val at: XilogPoint, val diameter: Float, override val style: XilogPathStyle?) : XilogShape
}

internal data class XilogStockPalette(val board: Int, val edge: Int, val through: Int)
internal data class XilogBackFace(val shiftX: Float, val mirrorY: Float)
internal data class XilogMaterialWindow(val left: Float, val top: Float, val right: Float, val bottom: Float, val cellSize: Float) {
    fun query() = listOf(left, top, right, bottom, cellSize).joinToString(",")
}

internal class XilogStock(
    val columns: Int,
    val rows: Int,
    val cellSize: Float,
    val thickness: Float,
    private val samples: ByteArray,
    val palettes: List<XilogStockPalette>,
    val unknownTools: List<Int>,
    val untooled: Int,
    val origin: XilogPoint = XilogPoint(0f, 0f),
) {
    fun sample(column: Int, row: Int): Int {
        val position = (row * columns + column) * 2
        return (samples[position].toInt() and 0xff) or ((samples[position + 1].toInt() and 0xff) shl 8)
    }
}

internal data class XilogTopView(
    val width: Float,
    val height: Float,
    val unit: String,
    val geometry: List<XilogShape>,
    val warningCount: Int,
    val stock: XilogStock? = null,
    val backFace: XilogBackFace? = null,
)

internal class XilogPreviewException(message: String) : IOException(message)

internal class XilogTopViewClient(private val machine: CncMachine) {
    suspend fun materials(job: String): List<String> = withContext(Dispatchers.IO) {
        get(materialUrl(job).build()).objects("materials")
            .filter { it["pgmCount"].number() > 0f }
            .map { it["name"].textValue() ?: invalidPreview() }
    }

    suspend fun programs(job: String, material: String): List<String> = withContext(Dispatchers.IO) {
        get(materialUrl(job).addPathSegment(material).addPathSegment("pgms").build()).objects("pgms")
            .map { it["name"].textValue() ?: invalidPreview() }
    }

    suspend fun load(job: String, material: String, program: String, materialLayer: Boolean = false,
        window: XilogMaterialWindow? = null): XilogTopView = withContext(Dispatchers.IO) {
        val url = materialUrl(job)
            .addPathSegment(material)
            .addPathSegment("pgms")
            .addPathSegment(program)
            .addPathSegment("top-preview")
            .apply { if (materialLayer) addQueryParameter("material", "true") }
            .apply { if (window != null) addQueryParameter("window", window.query()) }
            .build()
        val root = get(url)
        if (root["machineId"].textValue() != machine.id || !program.equals(root["program"].textValue(), true)) {
            throw XilogPreviewException("The CNC returned a preview for a different machine or program.")
        }
        val view = decodePreview(root["preview"].objectValue())
        if ((materialLayer || window != null) && view.stock == null) {
            throw XilogPreviewException("Update Xilog Viewer and the Mix Service on ${machine.displayName} for the material view.")
        }
        view
    }

    private fun materialUrl(job: String): HttpUrl.Builder = machine.baseUrl.toHttpUrl().newBuilder()
        .addPathSegment("jobs")
        .addPathSegment(job)
        .addPathSegment("materials")

    private fun get(url: HttpUrl): JsonObject {
        val request = Request.Builder().url(url).build()
        return client.newCall(request).execute().use { response ->
            if (response.code == 404) throw XilogPreviewException("Program preview is unavailable on ${machine.displayName}.")
            val source = response.body?.source() ?: invalidPreview()
            if (source.request(MAX_RESPONSE + 1)) throw XilogPreviewException("This program is too large to preview.")
            val root = runCatching { JsonParser.parseString(source.readUtf8()) }.getOrNull().objectValue()
            if (!response.isSuccessful) {
                throw XilogPreviewException(root["error"].textValue() ?: "Could not preview the program.")
            }
            if (root["ok"]?.let { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean && it.asBoolean } != true) invalidPreview()
            root
        }
    }

    private companion object {
        const val MAX_RESPONSE = 32L * 1024 * 1024
        val client = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .callTimeout(18, TimeUnit.SECONDS)
            .followRedirects(false)
            .build()
    }
}

private fun JsonObject.objects(key: String): List<JsonObject> =
    get(key)?.takeIf { it.isJsonArray }?.asJsonArray?.map { it.objectValue() } ?: invalidPreview()

private fun decodePreview(preview: JsonObject): XilogTopView {
    val panel = preview["panel"].objectValue()
    val width = panel["width"].number()
    val height = panel["height"].number()
    val unit = panel["unit"].textValue()?.takeIf { it == "in" || it == "mm" } ?: invalidPreview()
    if (width <= 0f || height <= 0f) invalidPreview()
    val geometry = preview["geometry"]?.takeIf { it.isJsonArray }?.asJsonArray ?: invalidPreview()
    val warnings = preview["warningCount"].number()
    if (warnings < 0f || warnings % 1f != 0f) invalidPreview()
    if (geometry.size() > 250_000) invalidPreview()
    val backFace = preview["backFace"]?.objectValue()?.let { mapping ->
        XilogBackFace(mapping["shiftX"].number(), mapping["mirrorY"].number())
    }
    return XilogTopView(width, height, unit, geometry.map { element ->
        val shape = element.objectValue()
        val style = if (shape.has("colors")) {
            val colors = shape["colors"].arrayOfSize(2)
            val through = shape["through"]?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean
                ?: invalidPreview()
            XilogPathStyle(colors[0].unsignedInt(0xffffffL), colors[1].unsignedInt(0xffffffL), through)
        } else null
        when (shape["kind"].textValue()) {
            "line" -> XilogShape.Line(shape["from"].point(), shape["to"].point(), style)
            "arc" -> XilogShape.Arc(shape["from"].point(), shape["center"].point(), shape["sweep"].number(), style)
            "bore" -> XilogShape.Bore(shape["at"].point(), shape["diameter"].number().also { if (it < 0f) invalidPreview() }, style)
            else -> invalidPreview()
        }
    }, warnings.toInt(), preview["stock"]?.let { decodeStock(it.objectValue()) }, backFace)
}

private fun decodeStock(stock: JsonObject): XilogStock {
    val columns = stock["columns"].unsignedInt(2048)
    val rows = stock["rows"].unsignedInt(2048)
    val cellSize = stock["cellSize"].number()
    val thickness = stock["thickness"].number()
    if (columns == 0 || rows == 0 || columns * rows > 2_400_000 || cellSize <= 0f || thickness <= 0f) invalidPreview()
    val encoded = stock["depth"].textValue() ?: invalidPreview()
    if (encoded.length > 8_000_000) invalidPreview()
    val depth = ByteArray(columns * rows * 2)
    try {
        val compressed = Base64.getDecoder().decode(encoded)
        InflaterInputStream(ByteArrayInputStream(compressed)).use { stream ->
            var received = 0
            while (received < depth.size) {
                val count = stream.read(depth, received, depth.size - received)
                if (count <= 0) invalidPreview()
                received += count
            }
            if (stream.read() != -1) invalidPreview()
        }
    } catch (_: IllegalArgumentException) {
        invalidPreview()
    } catch (_: IOException) {
        invalidPreview()
    }
    val palettes = stock["palettes"].arrayOfSize(2).map { value ->
        val colors = value.arrayOfSize(3)
        XilogStockPalette(colors[0].unsignedInt(0xffffffL), colors[1].unsignedInt(0xffffffL), colors[2].unsignedInt(0xffffffffL))
    }
    val tools = stock["unknownTools"]?.takeIf { it.isJsonArray }?.asJsonArray?.map { it.unsignedInt(65535) }
        ?: invalidPreview()
    return XilogStock(columns, rows, cellSize, thickness, depth, palettes, tools, stock["untooled"].unsignedInt(250_000),
        stock["origin"]?.point() ?: XilogPoint(0f, 0f))
}

private fun JsonElement?.arrayOfSize(size: Int) =
    this?.takeIf { it.isJsonArray && it.asJsonArray.size() == size }?.asJsonArray ?: invalidPreview()

private fun JsonElement?.unsignedInt(max: Long): Int {
    val number = this?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asDouble ?: invalidPreview()
    if (number !in 0.0..max.toDouble() || number % 1.0 != 0.0) invalidPreview()
    return number.toLong().toInt()
}

private fun JsonElement?.objectValue(): JsonObject = this?.takeIf { it.isJsonObject }?.asJsonObject ?: invalidPreview()

private fun JsonElement?.textValue(): String? = this?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString

private fun JsonElement?.number(): Float = this
    ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }
    ?.asFloat
    ?.takeIf { it.isFinite() && it in -1_000_000f..1_000_000f } ?: invalidPreview()

private fun JsonElement?.point(): XilogPoint {
    val point = this?.takeIf { it.isJsonArray && it.asJsonArray.size() == 2 }?.asJsonArray ?: invalidPreview()
    return XilogPoint(point[0].number(), point[1].number())
}

private fun invalidPreview(): Nothing = throw XilogPreviewException("The CNC returned an invalid program preview.")
