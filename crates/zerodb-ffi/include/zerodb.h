#ifndef ZERODB_H
#define ZERODB_H

#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

typedef struct ZeroDbDspHandle ZeroDbDspHandle;
typedef struct ZeroDbPlayerHandle ZeroDbPlayerHandle;

typedef enum ZeroDbFilterType {
    ZERODB_FILTER_PEAK = 0,
    ZERODB_FILTER_LOW_SHELF = 1,
    ZERODB_FILTER_HIGH_SHELF = 2,
    ZERODB_FILTER_LOW_PASS = 3,
    ZERODB_FILTER_HIGH_PASS = 4
} ZeroDbFilterType;

typedef struct ZeroDbPeqBand {
    bool enabled;
    ZeroDbFilterType filter_type;
    double freq_hz;
    double q;
    double gain_db;
} ZeroDbPeqBand;

// Standalone DSP C-ABI
ZeroDbDspHandle* zerodb_dsp_create(double sample_rate, double fade_in_ms, double digital_ceiling_db);
void zerodb_dsp_destroy(ZeroDbDspHandle* handle);
void zerodb_dsp_set_sample_rate(ZeroDbDspHandle* handle, double sample_rate);
void zerodb_dsp_set_bypass(ZeroDbDspHandle* handle, bool bypass);
void zerodb_dsp_set_bands(ZeroDbDspHandle* handle, const ZeroDbPeqBand* bands, size_t count);
void zerodb_dsp_trigger_soft_fade_in(ZeroDbDspHandle* handle);
double zerodb_dsp_get_auto_preamp_db(const ZeroDbDspHandle* handle);
uint64_t zerodb_dsp_get_clipped_samples(const ZeroDbDspHandle* handle);
void zerodb_dsp_process_interleaved_f32(ZeroDbDspHandle* handle, float* interleaved_stereo, size_t frame_count);

// Full PlaybackPipeline C-ABI (Symphonia + Rubato + PEQ + Anti-Blast)
ZeroDbPlayerHandle* zerodb_player_open(const char* path_utf8, uint32_t output_sample_rate, double digital_ceiling_db);
void zerodb_player_destroy(ZeroDbPlayerHandle* handle);
double zerodb_player_apply_autoeq_txt(ZeroDbPlayerHandle* handle, const char* autoeq_txt_utf8);
size_t zerodb_player_render_f32(ZeroDbPlayerHandle* handle, float* out_f32, size_t frame_count);

#ifdef __cplusplus
}
#endif

#endif /* ZERODB_H */
