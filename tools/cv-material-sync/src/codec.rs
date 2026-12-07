//! The encoder is linked into the EXE: no Python, command-line codec, or runtime install.
pub struct EncodedTexture {
    pub bytes: Vec<u8>,
    pub width: u32,
    pub height: u32,
    pub icc_normalized: bool,
}
use anyhow::{Context, Result, bail};
use image::{DynamicImage, ImageDecoder, ImageReader};
use moxcms::{ColorProfile, DataColorSpace, Layout, TransformOptions};
use std::io::Cursor;
use zune_core::{bit_depth::BitDepth, colorspace::ColorSpace, options::EncoderOptions};

pub fn encode(source: &[u8]) -> Result<EncodedTexture> {
    let reader = ImageReader::new(Cursor::new(source)).with_guessed_format()?;
    let mut decoder = reader.into_decoder().context("Unsupported texture image")?;
    let (width, height) = decoder.dimensions();
    if width == 0 || height == 0 || u64::from(width) * u64::from(height) > 100_000_000 {
        bail!("Texture is empty or exceeds 100 million pixels");
    }
    let icc = decoder
        .icc_profile()
        .context("Cannot read texture color profile")?;
    let image = DynamicImage::from_decoder(decoder)?;
    let mut rgba = image.to_rgba8().into_raw();
    if let Some(profile) = &icc {
        let profile =
            ColorProfile::new_from_slice(profile).context("Invalid texture color profile")?;
        let (layout, pixels) = match profile.color_space {
            DataColorSpace::Rgb => (Layout::Rgba, rgba.clone()),
            DataColorSpace::Gray => (Layout::GrayAlpha, image.to_luma_alpha8().into_raw()),
            _ => bail!("Texture color profile must be RGB or grayscale"),
        };
        profile
            .create_transform_8bit(
                layout,
                &ColorProfile::new_srgb(),
                Layout::Rgba,
                TransformOptions::default(),
            )?
            .transform(&pixels, &mut rgba)?;
    }
    let options = EncoderOptions::new(
        width as usize,
        height as usize,
        ColorSpace::RGBA,
        BitDepth::Eight,
    )
    .set_num_threads(1);
    let mut bytes = Vec::new();
    zune_jpegxl::JxlSimpleEncoder::new(&rgba, options)
        .encode(&mut bytes)
        .map_err(|e| anyhow::anyhow!("JXL encoding failed: {e:?}"))?;
    Ok(EncodedTexture {
        bytes,
        width,
        height,
        icc_normalized: icc.is_some(),
    })
}
