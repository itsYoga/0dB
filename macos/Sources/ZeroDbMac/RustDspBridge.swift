import CZeroDb
import Foundation

/// Safe Swift bridge to the shared Rust `zerodb-dsp` 64-bit Cytomic TPT SVF engine (`libzerodb_ffi.a`).
final class RustDspBridge {
    private var handle: OpaquePointer?

    init(sampleRate: Double = 48000.0, ceilingDb: Double = 0.0) {
        self.handle = zerodb_dsp_create(sampleRate, 400.0, ceilingDb)
    }

    deinit {
        if let h = handle {
            zerodb_dsp_destroy(h)
        }
    }

    func setSampleRate(_ rate: Double) {
        guard let h = handle else { return }
        zerodb_dsp_set_sample_rate(h, rate)
    }

    func setBypass(_ bypass: Bool) {
        guard let h = handle else { return }
        zerodb_dsp_set_bypass(h, bypass)
    }

    /// Parses standard AutoEq / Squiglink `ParametricEQ.txt` and pushes bands into the Rust f64 DSP engine.
    /// Returns `(bandCount, autoPreampDb)`.
    func applyAutoEqText(_ raw: String) -> (Int, Double) {
        guard let h = handle else { return (0, 0.0) }
        var cBands: [ZeroDbPeqBand] = []

        for line in raw.components(separatedBy: .newlines) {
            let trimmed = line.trimmingCharacters(in: .whitespaces)
            guard trimmed.hasPrefix("Filter") else { continue }
            let tokens = trimmed.split(whereSeparator: { $0 == " " || $0 == "\t" }).map(String.init)
            let enabled = tokens.contains("ON")
            guard let fcIdx = tokens.firstIndex(of: "Fc"), fcIdx + 1 < tokens.count,
                  let freq = Double(tokens[fcIdx + 1]) else { continue }
            let gain = tokens.firstIndex(of: "Gain").flatMap { $0 + 1 < tokens.count ? Double(tokens[$0 + 1]) : nil } ?? 0.0
            let q = tokens.firstIndex(of: "Q").flatMap { $0 + 1 < tokens.count ? Double(tokens[$0 + 1]) : nil } ?? 0.707

            let filterType: ZeroDbFilterType
            if tokens.contains("LSC") || tokens.contains("LS") {
                filterType = ZERODB_FILTER_LOW_SHELF
            } else if tokens.contains("HSC") || tokens.contains("HS") {
                filterType = ZERODB_FILTER_HIGH_SHELF
            } else if tokens.contains("LP") || tokens.contains("LPF") {
                filterType = ZERODB_FILTER_LOW_PASS
            } else if tokens.contains("HP") || tokens.contains("HPF") {
                filterType = ZERODB_FILTER_HIGH_PASS
            } else {
                filterType = ZERODB_FILTER_PEAK
            }

            cBands.append(ZeroDbPeqBand(
                enabled: enabled,
                filter_type: filterType,
                freq_hz: freq,
                q: q,
                gain_db: gain
            ))
        }

        cBands.withUnsafeBufferPointer { buf in
            zerodb_dsp_set_bands(h, buf.baseAddress, buf.count)
        }
        let preamp = zerodb_dsp_get_auto_preamp_db(h)
        return (cBands.count, preamp)
    }
}
