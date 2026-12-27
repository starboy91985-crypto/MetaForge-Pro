package com.starboyzind.metaforgepro.data

import com.starboyzind.metaforgepro.metadata.EditableMetadata
import org.json.JSONObject

object PresetCodec {

    fun toJson(m: EditableMetadata): String {
        return JSONObject().apply {
            put("make", m.make)
            put("model", m.model)
            put("lensModel", m.lensModel)
            put("focalLength", m.focalLength)
            put("fNumber", m.fNumber)
            put("exposureTime", m.exposureTime)
            put("iso", m.iso)
            put("flash", m.flash)
            put("whiteBalance", m.whiteBalance)
            put("meteringMode", m.meteringMode)
            put("dateTimeOriginal", m.dateTimeOriginal)
            put("dateTimeDigitized", m.dateTimeDigitized)
            put("subSecTime", m.subSecTime)
            put("offsetTimeOriginal", m.offsetTimeOriginal)
            put("latitude", m.latitude)
            put("longitude", m.longitude)
            put("altitude", m.altitude)
            put("artist", m.artist)
            put("copyright", m.copyright)
            put("software", m.software)
            put("userComment", m.userComment)
            put("imageDescription", m.imageDescription)
            put("orientation", m.orientation)
        }.toString()
    }

    fun fromJson(json: String): EditableMetadata {
        val o = JSONObject(json)
        return EditableMetadata(
            make = o.optString("make", ""),
            model = o.optString("model", ""),
            lensModel = o.optString("lensModel", ""),
            focalLength = o.optString("focalLength", ""),
            fNumber = o.optString("fNumber", ""),
            exposureTime = o.optString("exposureTime", ""),
            iso = o.optString("iso", ""),
            flash = o.optString("flash", ""),
            whiteBalance = o.optString("whiteBalance", ""),
            meteringMode = o.optString("meteringMode", ""),
            dateTimeOriginal = o.optString("dateTimeOriginal", ""),
            dateTimeDigitized = o.optString("dateTimeDigitized", ""),
            subSecTime = o.optString("subSecTime", ""),
            offsetTimeOriginal = o.optString("offsetTimeOriginal", ""),
            latitude = o.optString("latitude", ""),
            longitude = o.optString("longitude", ""),
            altitude = o.optString("altitude", ""),
            artist = o.optString("artist", ""),
            copyright = o.optString("copyright", ""),
            software = o.optString("software", ""),
            userComment = o.optString("userComment", ""),
            imageDescription = o.optString("imageDescription", ""),
            orientation = o.optString("orientation", "1")
        )
    }

    fun applyPresetOverlay(current: EditableMetadata, preset: EditableMetadata): EditableMetadata {
        return current.copy(
            make = preset.make.ifBlank { current.make },
            model = preset.model.ifBlank { current.model },
            lensModel = preset.lensModel.ifBlank { current.lensModel },
            artist = preset.artist.ifBlank { current.artist },
            copyright = preset.copyright.ifBlank { current.copyright },
            software = preset.software.ifBlank { current.software },
            userComment = preset.userComment.ifBlank { current.userComment },
            imageDescription = preset.imageDescription.ifBlank { current.imageDescription }
        )
    }
}
