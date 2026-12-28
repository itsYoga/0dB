package com.zerodb.audio.usb

/**
 * Dynamic UAC 1.0 / UAC 2.0 raw USB descriptor parser.
 *
 * Walks `UsbDeviceConnection.getRawDescriptors()` to locate:
 * 1. AudioControl (AC) interface number and UAC protocol version (1.0 vs 2.0).
 * 2. Output Terminal for Headphones/Speaker/Headset (avoiding Microphone capture paths).
 * 3. Upstream playback Feature Unit ID supporting Volume control.
 */
object UacDescriptorParser {

    enum class UacVersion(val numeric: Int) {
        UAC_1_0(1),
        UAC_2_0(2),
        UAC_3_0(3),
    }

    data class PlaybackFeatureUnit(
        val uacVersion: UacVersion,
        val acInterfaceNumber: Int,
        val featureUnitId: Int,
        val outputTerminalType: Int,
    )

    private const val DESC_INTERFACE = 0x04
    private const val DESC_CS_INTERFACE = 0x24

    private const val USB_CLASS_AUDIO = 0x01
    private const val SUBCLASS_AUDIOCONTROL = 0x01
    private const val PROTOCOL_UAC2 = 0x20
    private const val PROTOCOL_UAC3 = 0x30

    private const val CS_SUBTYPE_INPUT_TERMINAL = 0x02
    private const val CS_SUBTYPE_OUTPUT_TERMINAL = 0x03
    private const val CS_SUBTYPE_FEATURE_UNIT = 0x06

    private const val TERMINAL_USB_STREAMING = 0x0101

    private data class TerminalInfo(val id: Int, val type: Int, val sourceId: Int)
    private data class FeatureUnitInfo(val id: Int, val sourceId: Int, val hasVolumeControl: Boolean)

    fun findPlaybackFeatureUnit(rawDescriptors: ByteArray): PlaybackFeatureUnit? {
        var idx = 0
        var inAudioControl = false
        var acInterfaceNumber = -1
        var uacVersion = UacVersion.UAC_1_0

        val inputTerminals = mutableMapOf<Int, Int>() // id -> terminalType
        val outputTerminals = mutableListOf<TerminalInfo>()
        val featureUnits = mutableMapOf<Int, FeatureUnitInfo>()

        while (idx + 2 <= rawDescriptors.size) {
            val length = rawDescriptors[idx].toInt() and 0xFF
            if (length < 2 || idx + length > rawDescriptors.size) break
            val descType = rawDescriptors[idx + 1].toInt() and 0xFF

            if (descType == DESC_INTERFACE && length >= 9) {
                val ifaceNum = rawDescriptors[idx + 2].toInt() and 0xFF
                val ifaceClass = rawDescriptors[idx + 5].toInt() and 0xFF
                val ifaceSubClass = rawDescriptors[idx + 6].toInt() and 0xFF
                val ifaceProtocol = rawDescriptors[idx + 7].toInt() and 0xFF

                if (ifaceClass == USB_CLASS_AUDIO && ifaceSubClass == SUBCLASS_AUDIOCONTROL) {
                    inAudioControl = true
                    acInterfaceNumber = ifaceNum
                    uacVersion = when (ifaceProtocol) {
                        PROTOCOL_UAC3 -> UacVersion.UAC_3_0
                        PROTOCOL_UAC2 -> UacVersion.UAC_2_0
                        else -> UacVersion.UAC_1_0
                    }
                } else {
                    inAudioControl = false
                }
            } else if (inAudioControl && descType == DESC_CS_INTERFACE && length >= 4) {
                val subtype = rawDescriptors[idx + 2].toInt() and 0xFF
                when (subtype) {
                    CS_SUBTYPE_INPUT_TERMINAL -> if (length >= 6) {
                        val id = rawDescriptors[idx + 3].toInt() and 0xFF
                        val type = readU16Le(rawDescriptors, idx + 4)
                        inputTerminals[id] = type
                    }

                    CS_SUBTYPE_OUTPUT_TERMINAL -> if (length >= 8) {
                        val id = rawDescriptors[idx + 3].toInt() and 0xFF
                        val type = readU16Le(rawDescriptors, idx + 4)
                        val sourceId = rawDescriptors[idx + 7].toInt() and 0xFF
                        outputTerminals += TerminalInfo(id, type, sourceId)
                    }

                    CS_SUBTYPE_FEATURE_UNIT -> {
                        val unitId = rawDescriptors[idx + 3].toInt() and 0xFF
                        val sourceId = rawDescriptors[idx + 4].toInt() and 0xFF
                        val hasVol = if (uacVersion == UacVersion.UAC_2_0) {
                            // UAC2: bmaControls(0) starts at offset 5 (4 bytes); bits [3:2] == 0b11 => Volume RW
                            length >= 9 && (((rawDescriptors[idx + 5].toInt() and 0x0C) == 0x0C) ||
                                (length >= 13 && (rawDescriptors[idx + 9].toInt() and 0x0C) == 0x0C))
                        } else {
                            // UAC1: bControlSize at offset 5, bmaControls(0) at offset 6; bit 1 (0x02) => Volume
                            val ctrlSize = if (length >= 6) rawDescriptors[idx + 5].toInt() and 0xFF else 0
                            ctrlSize > 0 && length >= 6 + ctrlSize && (
                                ((rawDescriptors[idx + 6].toInt() and 0x02) != 0) ||
                                    (length >= 6 + ctrlSize * 2 && (rawDescriptors[idx + 6 + ctrlSize].toInt() and 0x02) != 0)
                                )
                        }
                        featureUnits[unitId] = FeatureUnitInfo(unitId, sourceId, hasVol)
                    }
                }
            }

            idx += length
        }

        if (acInterfaceNumber < 0) return null

        // UAC3 BADD (Basic Audio Device Definition, e.g., Apple Dongle on Pixel):
        // class-specific descriptors are omitted and playback Feature Unit is fixed at ID 2.
        if (uacVersion == UacVersion.UAC_3_0 && outputTerminals.isEmpty() && featureUnits.isEmpty()) {
            return PlaybackFeatureUnit(
                uacVersion = UacVersion.UAC_3_0,
                acInterfaceNumber = acInterfaceNumber,
                featureUnitId = 2,
                outputTerminalType = 0x0302,
            )
        }

        // Trace upstream from playback Output Terminals (0x03xx Speaker/Headphones, 0x04xx Headset)
        for (ot in outputTerminals) {
            val highByte = (ot.type shr 8) and 0xFF
            if (highByte != 0x03 && highByte != 0x04) continue

            var cursor = ot.sourceId
            var candidateFu: FeatureUnitInfo? = null
            var hops = 0
            while (hops < 8) {
                if (inputTerminals[cursor] == TERMINAL_USB_STREAMING) {
                    if (candidateFu != null) {
                        return PlaybackFeatureUnit(
                            uacVersion = uacVersion,
                            acInterfaceNumber = acInterfaceNumber,
                            featureUnitId = candidateFu.id,
                            outputTerminalType = ot.type,
                        )
                    }
                    break
                }
                val fu = featureUnits[cursor] ?: break
                if (fu.hasVolumeControl && candidateFu == null) {
                    candidateFu = fu
                }
                cursor = fu.sourceId
                hops++
            }
        }

        return null
    }

    private fun readU16Le(buf: ByteArray, offset: Int): Int {
        return (buf[offset].toInt() and 0xFF) or ((buf[offset + 1].toInt() and 0xFF) shl 8)
    }
}
