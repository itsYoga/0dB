import SwiftUI

private let obsidianBg = Color(red: 0.047, green: 0.051, blue: 0.063)
private let charcoalCard = Color(red: 0.086, green: 0.094, blue: 0.114)
private let studioAmber = Color(red: 0.941, green: 0.706, blue: 0.161)
private let studioEmerald = Color(red: 0.133, green: 0.773, blue: 0.369)

@main
struct ZeroDbMacApp: App {
    @StateObject private var hal = CoreAudioHalMonitor()

    var body: some Scene {
        WindowGroup("0dB — macOS Studio") {
            ZeroDbMacDashboardView(hal: hal)
                .frame(minWidth: 460, minHeight: 540)
                .preferredColorScheme(.dark)
        }

        MenuBarExtra {
            ZeroDbMenuBarView(hal: hal)
        } label: {
            let rateLabel = hal.activeDevice.map { formatKhzShort($0.nominalSampleRate) } ?? "--"
            Label("0dB \(rateLabel)", systemImage: "waveform")
        }
        .menuBarExtraStyle(.window)
    }
}

struct ZeroDbMacDashboardView: View {
    @ObservedObject var hal: CoreAudioHalMonitor
    @State private var peqText: String = """
    Filter 1: ON LSC Fc 85.0 Hz Gain 1.00 dB Q 0.71
    Filter 2: ON PK Fc 220.0 Hz Gain -0.60 dB Q 1.40
    Filter 3: ON PK Fc 2800.0 Hz Gain -1.00 dB Q 2.20
    Filter 4: ON HSC Fc 11000.0 Hz Gain 0.60 dB Q 0.71
    """
    @State private var rustBandCount: Int = 0
    @State private var rustAutoPreampDb: Double = 0.0
    private let dsp = RustDspBridge()

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("0dB")
                            .font(.system(size: 28, weight: .bold))
                        Text("macOS CoreAudio HAL & Rust 64-bit PEQ")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                    Spacer()
                    Button("Refresh") { hal.refresh() }
                        .buttonStyle(.bordered)
                }

                // Active CoreAudio Output Device & Telemetry
                VStack(alignment: .leading, spacing: 10) {
                    Text("OUTPUT DEVICE & FORMAT")
                        .font(.caption2.weight(.semibold))
                        .foregroundStyle(.secondary)

                    if let dev = hal.activeDevice {
                        HStack {
                            VStack(alignment: .leading, spacing: 4) {
                                Text(dev.name)
                                    .font(.headline)
                                Text("\(dev.transportLabel) · \(dev.bitDepth)-bit · \(dev.channels) ch")
                                    .font(.subheadline)
                                    .foregroundStyle(.secondary)
                            }
                            Spacer()
                            Text(formatKhz(dev.nominalSampleRate))
                                .font(.system(.title3, design: .monospaced).weight(.semibold))
                                .foregroundStyle(studioAmber)
                        }

                        Divider().opacity(0.25)

                        Text("Sample Rate Switch (CoreAudio HAL)")
                            .font(.caption)
                            .foregroundStyle(.secondary)

                        LazyVGrid(columns: [GridItem(.adaptive(minimum: 84))], spacing: 8) {
                            ForEach(dev.supportedSampleRates, id: \.self) { rate in
                                let isActive = abs(rate - dev.nominalSampleRate) < 1.0
                                Button {
                                    hal.setSampleRate(rate, on: dev.id)
                                    dsp.setSampleRate(rate)
                                } label: {
                                    Text(formatKhz(rate))
                                        .font(.system(.caption, design: .monospaced).weight(.semibold))
                                        .frame(maxWidth: .infinity)
                                        .padding(.vertical, 7)
                                        .background(isActive ? studioAmber : Color.white.opacity(0.08))
                                        .foregroundStyle(isActive ? obsidianBg : .primary)
                                        .clipShape(RoundedRectangle(cornerRadius: 8))
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }

                    if hal.outputDevices.count > 1 {
                        Divider().opacity(0.25)
                        ForEach(hal.outputDevices) { dev in
                            let selected = dev.id == hal.activeDevice?.id
                            Button {
                                hal.setDefaultOutputDevice(dev.id)
                            } label: {
                                HStack {
                                    Circle()
                                        .fill(selected ? studioEmerald : Color.gray.opacity(0.4))
                                        .frame(width: 8, height: 8)
                                    Text(dev.name)
                                        .font(.subheadline)
                                    Spacer()
                                    Text("\(dev.transportLabel) · \(formatKhzShort(dev.nominalSampleRate))")
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                                .padding(.vertical, 4)
                            }
                            .buttonStyle(.plain)
                        }
                    }

                    Text(hal.statusMessage)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                .padding(16)
                .background(charcoalCard)
                .clipShape(RoundedRectangle(cornerRadius: 14))

                // Shared Rust 64-bit Cytomic SVF PEQ Profile Verifier
                VStack(alignment: .leading, spacing: 10) {
                    HStack {
                        Text("SHARED RUST 64-BIT PEQ ENGINE")
                            .font(.caption2.weight(.semibold))
                            .foregroundStyle(.secondary)
                        Spacer()
                        Text("Auto Preamp: \(String(format: "%.1f dB", rustAutoPreampDb))")
                            .font(.system(.caption, design: .monospaced).weight(.semibold))
                            .foregroundStyle(studioAmber)
                    }

                    TextEditor(text: $peqText)
                        .font(.system(.caption, design: .monospaced))
                        .frame(height: 110)
                        .scrollContentBackground(.hidden)
                        .padding(8)
                        .background(obsidianBg)
                        .clipShape(RoundedRectangle(cornerRadius: 8))

                    HStack {
                        Text("\(rustBandCount) active f64 Cytomic TPT SVF bands")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                        Spacer()
                        Button("Apply to Rust DSP") {
                            let (count, preamp) = dsp.applyAutoEqText(peqText)
                            rustBandCount = count
                            rustAutoPreampDb = preamp
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(studioAmber)
                    }
                }
                .padding(16)
                .background(charcoalCard)
                .clipShape(RoundedRectangle(cornerRadius: 14))
            }
            .padding(20)
        }
        .background(obsidianBg)
        .onAppear {
            let (count, preamp) = dsp.applyAutoEqText(peqText)
            rustBandCount = count
            rustAutoPreampDb = preamp
        }
    }
}

struct ZeroDbMenuBarView: View {
    @ObservedObject var hal: CoreAudioHalMonitor

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            if let dev = hal.activeDevice {
                Text(dev.name).font(.headline)
                Text("\(dev.transportLabel) · \(formatKhz(dev.nominalSampleRate)) · \(dev.bitDepth)-bit")
                    .font(.caption)
                    .foregroundStyle(.secondary)

                Divider()

                ForEach(dev.supportedSampleRates, id: \.self) { rate in
                    let isActive = abs(rate - dev.nominalSampleRate) < 1.0
                    Button {
                        hal.setSampleRate(rate, on: dev.id)
                    } label: {
                        HStack {
                            Text(formatKhz(rate))
                            Spacer()
                            if isActive { Image(systemName: "checkmark") }
                        }
                    }
                    .buttonStyle(.plain)
                }
            } else {
                Text("No Output Device").foregroundStyle(.secondary)
            }
            Divider()
            Button("Quit 0dB") { NSApplication.shared.terminate(nil) }
                .buttonStyle(.plain)
        }
        .padding(14)
        .frame(width: 240)
    }
}

private func formatKhz(_ hz: Double) -> String {
    let khz = hz / 1000.0
    if khz.truncatingRemainder(dividingBy: 1.0) == 0 {
        return String(format: "%.0f kHz", khz)
    }
    return String(format: "%.1f kHz", khz)
}

private func formatKhzShort(_ hz: Double) -> String {
    let khz = hz / 1000.0
    if khz.truncatingRemainder(dividingBy: 1.0) == 0 {
        return String(format: "%.0fk", khz)
    }
    return String(format: "%.1fk", khz)
}
