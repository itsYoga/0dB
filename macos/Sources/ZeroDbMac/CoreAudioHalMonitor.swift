import CoreAudio
import Foundation

struct MacAudioDeviceInfo: Identifiable, Hashable {
    let id: AudioDeviceID
    let name: String
    let transportLabel: String
    let nominalSampleRate: Double
    let supportedSampleRates: [Double]
    let bitDepth: UInt32
    let channels: UInt32
}

/// Real-time macOS CoreAudio HAL monitor & sample-rate switcher for
/// MacBook Pro M1 Pro (96 kHz adaptive jack) and external USB-C DACs.
@MainActor
final class CoreAudioHalMonitor: ObservableObject {
    @Published var outputDevices: [MacAudioDeviceInfo] = []
    @Published var activeDevice: MacAudioDeviceInfo?
    @Published var statusMessage: String = "CoreAudio HAL Ready"

    private let listenerQueue = DispatchQueue(label: "com.zerodb.macos.coreaudio.hal")
    private var defaultDeviceListenerInstalled = false

    init() {
        refresh()
        installSystemListeners()
    }

    func refresh() {
        let defaultId = getDefaultOutputDeviceID()
        let allIds = getAllAudioDeviceIDs()

        var outputs: [MacAudioDeviceInfo] = []
        for devId in allIds {
            let channels = getOutputChannelCount(devId)
            guard channels > 0 else { continue }
            let info = MacAudioDeviceInfo(
                id: devId,
                name: getDeviceName(devId),
                transportLabel: getTransportLabel(devId),
                nominalSampleRate: getNominalSampleRate(devId),
                supportedSampleRates: getSupportedSampleRates(devId),
                bitDepth: getOutputBitDepth(devId),
                channels: channels
            )
            outputs.append(info)
        }

        self.outputDevices = outputs
        self.activeDevice = outputs.first(where: { $0.id == defaultId }) ?? outputs.first
    }

    func setDefaultOutputDevice(_ deviceId: AudioDeviceID) {
        var dev = deviceId
        var addr = AudioObjectPropertyAddress(
            mSelector: kAudioHardwarePropertyDefaultOutputDevice,
            mScope: kAudioObjectPropertyScopeGlobal,
            mElement: kAudioObjectPropertyElementMain
        )
        let status = AudioObjectSetPropertyData(
            AudioObjectID(kAudioObjectSystemObject),
            &addr,
            0,
            nil,
            UInt32(MemoryLayout<AudioDeviceID>.size),
            &dev
        )
        if status == noErr {
            statusMessage = "Switched default output device"
            refresh()
        } else {
            statusMessage = "CoreAudio switch failed (OSStatus \(status))"
        }
    }

    func setSampleRate(_ rateHz: Double, on deviceId: AudioDeviceID) {
        var rate = rateHz
        var addr = AudioObjectPropertyAddress(
            mSelector: kAudioDevicePropertyNominalSampleRate,
            mScope: kAudioObjectPropertyScopeGlobal,
            mElement: kAudioObjectPropertyElementMain
        )
        let status = AudioObjectSetPropertyData(
            deviceId,
            &addr,
            0,
            nil,
            UInt32(MemoryLayout<Float64>.size),
            &rate
        )
        if status == noErr {
            statusMessage = String(format: "Sample rate locked to %.1f kHz", rateHz / 1000.0)
            refresh()
        } else {
            statusMessage = "Sample rate switch blocked (OSStatus \(status))"
        }
    }

    private func installSystemListeners() {
        guard !defaultDeviceListenerInstalled else { return }
        defaultDeviceListenerInstalled = true

        var defaultAddr = AudioObjectPropertyAddress(
            mSelector: kAudioHardwarePropertyDefaultOutputDevice,
            mScope: kAudioObjectPropertyScopeGlobal,
            mElement: kAudioObjectPropertyElementMain
        )
        AudioObjectAddPropertyListenerBlock(
            AudioObjectID(kAudioObjectSystemObject),
            &defaultAddr,
            listenerQueue
        ) { [weak self] _, _ in
            Task { @MainActor in self?.refresh() }
        }

        var devicesAddr = AudioObjectPropertyAddress(
            mSelector: kAudioHardwarePropertyDevices,
            mScope: kAudioObjectPropertyScopeGlobal,
            mElement: kAudioObjectPropertyElementMain
        )
        AudioObjectAddPropertyListenerBlock(
            AudioObjectID(kAudioObjectSystemObject),
            &devicesAddr,
            listenerQueue
        ) { [weak self] _, _ in
            Task { @MainActor in self?.refresh() }
        }
    }

    // MARK: - Low-Level CoreAudio HAL Queries

    private func getDefaultOutputDeviceID() -> AudioDeviceID {
        var devId = AudioDeviceID(0)
        var size = UInt32(MemoryLayout<AudioDeviceID>.size)
        var addr = AudioObjectPropertyAddress(
            mSelector: kAudioHardwarePropertyDefaultOutputDevice,
            mScope: kAudioObjectPropertyScopeGlobal,
            mElement: kAudioObjectPropertyElementMain
        )
        AudioObjectGetPropertyData(AudioObjectID(kAudioObjectSystemObject), &addr, 0, nil, &size, &devId)
        return devId
    }

    private func getAllAudioDeviceIDs() -> [AudioDeviceID] {
        var addr = AudioObjectPropertyAddress(
            mSelector: kAudioHardwarePropertyDevices,
            mScope: kAudioObjectPropertyScopeGlobal,
            mElement: kAudioObjectPropertyElementMain
        )
        var size: UInt32 = 0
        guard AudioObjectGetPropertyDataSize(AudioObjectID(kAudioObjectSystemObject), &addr, 0, nil, &size) == noErr,
              size > 0 else { return [] }
        let count = Int(size) / MemoryLayout<AudioDeviceID>.size
        var ids = Array(repeating: AudioDeviceID(0), count: count)
        guard AudioObjectGetPropertyData(AudioObjectID(kAudioObjectSystemObject), &addr, 0, nil, &size, &ids) == noErr else {
            return []
        }
        return ids
    }

    private func getDeviceName(_ deviceId: AudioDeviceID) -> String {
        var cfName: Unmanaged<CFString>?
        var size = UInt32(MemoryLayout<Unmanaged<CFString>?>.size)
        var addr = AudioObjectPropertyAddress(
            mSelector: kAudioDevicePropertyDeviceNameCFString,
            mScope: kAudioObjectPropertyScopeGlobal,
            mElement: kAudioObjectPropertyElementMain
        )
        guard AudioObjectGetPropertyData(deviceId, &addr, 0, nil, &size, &cfName) == noErr,
              let name = cfName?.takeRetainedValue() as String? else {
            return "Audio Device #\(deviceId)"
        }
        return name
    }

    private func getTransportLabel(_ deviceId: AudioDeviceID) -> String {
        var transport: UInt32 = 0
        var size = UInt32(MemoryLayout<UInt32>.size)
        var addr = AudioObjectPropertyAddress(
            mSelector: kAudioDevicePropertyTransportType,
            mScope: kAudioObjectPropertyScopeGlobal,
            mElement: kAudioObjectPropertyElementMain
        )
        guard AudioObjectGetPropertyData(deviceId, &addr, 0, nil, &size, &transport) == noErr else {
            return "Audio"
        }
        switch transport {
        case kAudioDeviceTransportTypeUSB: return "USB DAC"
        case kAudioDeviceTransportTypeBuiltIn: return "Built-in"
        case kAudioDeviceTransportTypeBluetooth, kAudioDeviceTransportTypeBluetoothLE: return "Bluetooth"
        case kAudioDeviceTransportTypeAirPlay: return "AirPlay"
        case kAudioDeviceTransportTypeHDMI, kAudioDeviceTransportTypeDisplayPort: return "HDMI / DP"
        default: return "CoreAudio"
        }
    }

    private func getNominalSampleRate(_ deviceId: AudioDeviceID) -> Double {
        var rate: Float64 = 48000.0
        var size = UInt32(MemoryLayout<Float64>.size)
        var addr = AudioObjectPropertyAddress(
            mSelector: kAudioDevicePropertyNominalSampleRate,
            mScope: kAudioObjectPropertyScopeGlobal,
            mElement: kAudioObjectPropertyElementMain
        )
        AudioObjectGetPropertyData(deviceId, &addr, 0, nil, &size, &rate)
        return rate
    }

    private func getSupportedSampleRates(_ deviceId: AudioDeviceID) -> [Double] {
        var addr = AudioObjectPropertyAddress(
            mSelector: kAudioDevicePropertyAvailableNominalSampleRates,
            mScope: kAudioObjectPropertyScopeGlobal,
            mElement: kAudioObjectPropertyElementMain
        )
        var size: UInt32 = 0
        guard AudioObjectGetPropertyDataSize(deviceId, &addr, 0, nil, &size) == noErr, size > 0 else {
            return [44100, 48000]
        }
        let count = Int(size) / MemoryLayout<AudioValueRange>.size
        var ranges = Array(repeating: AudioValueRange(), count: count)
        guard AudioObjectGetPropertyData(deviceId, &addr, 0, nil, &size, &ranges) == noErr else {
            return [44100, 48000]
        }
        let standardRates: [Double] = [44100, 48000, 88200, 96000, 176400, 192000, 352800, 384000]
        var supported = Set<Double>()
        for r in ranges {
            if r.mMinimum == r.mMaximum {
                supported.insert(r.mMinimum)
            } else {
                for std in standardRates where std >= r.mMinimum && std <= r.mMaximum {
                    supported.insert(std)
                }
            }
        }
        return supported.sorted()
    }

    private func getOutputChannelCount(_ deviceId: AudioDeviceID) -> UInt32 {
        var addr = AudioObjectPropertyAddress(
            mSelector: kAudioDevicePropertyStreamConfiguration,
            mScope: kAudioDevicePropertyScopeOutput,
            mElement: kAudioObjectPropertyElementMain
        )
        var size: UInt32 = 0
        guard AudioObjectGetPropertyDataSize(deviceId, &addr, 0, nil, &size) == noErr, size > 0 else {
            return 0
        }
        let rawPtr = UnsafeMutableRawPointer.allocate(byteCount: Int(size), alignment: MemoryLayout<AudioBufferList>.alignment)
        defer { rawPtr.deallocate() }
        guard AudioObjectGetPropertyData(deviceId, &addr, 0, nil, &size, rawPtr) == noErr else {
            return 0
        }
        let abl = UnsafeMutableAudioBufferListPointer(rawPtr.assumingMemoryBound(to: AudioBufferList.self))
        return abl.reduce(0) { $0 + $1.mNumberChannels }
    }

    private func getOutputBitDepth(_ deviceId: AudioDeviceID) -> UInt32 {
        var addr = AudioObjectPropertyAddress(
            mSelector: kAudioDevicePropertyStreams,
            mScope: kAudioDevicePropertyScopeOutput,
            mElement: kAudioObjectPropertyElementMain
        )
        var size: UInt32 = 0
        guard AudioObjectGetPropertyDataSize(deviceId, &addr, 0, nil, &size) == noErr,
              size >= MemoryLayout<AudioStreamID>.size else { return 24 }
        var streamIds = Array(repeating: AudioStreamID(0), count: Int(size) / MemoryLayout<AudioStreamID>.size)
        guard AudioObjectGetPropertyData(deviceId, &addr, 0, nil, &size, &streamIds) == noErr,
              let firstStream = streamIds.first else { return 24 }

        var asbd = AudioStreamBasicDescription()
        var fmtSize = UInt32(MemoryLayout<AudioStreamBasicDescription>.size)
        var fmtAddr = AudioObjectPropertyAddress(
            mSelector: kAudioStreamPropertyPhysicalFormat,
            mScope: kAudioObjectPropertyScopeGlobal,
            mElement: kAudioObjectPropertyElementMain
        )
        guard AudioObjectGetPropertyData(firstStream, &fmtAddr, 0, nil, &fmtSize, &asbd) == noErr else {
            return 24
        }
        return asbd.mBitsPerChannel > 0 ? asbd.mBitsPerChannel : 24
    }
}
