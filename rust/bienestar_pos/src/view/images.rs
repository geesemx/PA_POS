use eframe::egui;
use std::collections::HashMap;
use std::path::{Path, PathBuf};
use std::process::Command;

pub struct ImageCache {
    data_root: PathBuf,
    textures: HashMap<String, Option<egui::TextureHandle>>,
}

impl ImageCache {
    pub fn new() -> Self {
        let data_root = std::env::var_os("BIENESTARPOS_DATA")
            .map(PathBuf::from)
            .unwrap_or_else(|| {
                PathBuf::from(env!("CARGO_MANIFEST_DIR"))
                    .join("../..")
                    .join("data")
            });
        Self {
            data_root,
            textures: HashMap::new(),
        }
    }

    /// Lazily loads and caches a product image thumbnail as an egui texture.
    /// Limits decodes per frame using `budget` so scrolling remains smooth.
    pub fn get_or_load(
        &mut self,
        ctx: &egui::Context,
        rel_path: &str,
        budget: &mut usize,
    ) -> Option<&egui::TextureHandle> {
        let key = rel_path.trim();
        if key.is_empty() {
            return None;
        }
        if !self.textures.contains_key(key) {
            if *budget == 0 {
                ctx.request_repaint();
                return None;
            }
            *budget -= 1;
            let loaded = self
                .resolve_path(key)
                .and_then(|full| decode_thumbnail_ppm(&full, 160))
                .map(|color_image| {
                    ctx.load_texture(
                        format!("prod_img:{key}"),
                        color_image,
                        egui::TextureOptions::LINEAR,
                    )
                });
            self.textures.insert(key.to_owned(), loaded);
        }
        self.textures.get(key).and_then(|opt| opt.as_ref())
    }

    fn resolve_path(&self, rel_path: &str) -> Option<PathBuf> {
        let candidate = Path::new(rel_path);
        let full = if candidate.is_absolute() {
            candidate.to_path_buf()
        } else {
            self.data_root.join(candidate)
        };
        if full.is_file() {
            Some(full)
        } else {
            None
        }
    }
}

fn decode_thumbnail_ppm(path: &Path, max_dim: u32) -> Option<egui::ColorImage> {
    let size_arg = format!("{max_dim}x{max_dim}");
    let output = Command::new("magick")
        .arg(path)
        .args(["-auto-orient", "-thumbnail", &size_arg, "ppm:-"])
        .output()
        .or_else(|_| {
            Command::new("convert")
                .arg(path)
                .args(["-auto-orient", "-thumbnail", &size_arg, "ppm:-"])
                .output()
        })
        .ok()?;
    if !output.status.success() {
        return None;
    }
    parse_ppm_p6(&output.stdout)
}

pub fn parse_ppm_p6(bytes: &[u8]) -> Option<egui::ColorImage> {
    let mut i = 0;
    let skip_ws_and_comments = |pos: &mut usize| {
        while *pos < bytes.len() {
            let b = bytes[*pos];
            if b.is_ascii_whitespace() {
                *pos += 1;
            } else if b == b'#' {
                while *pos < bytes.len() && bytes[*pos] != b'\n' {
                    *pos += 1;
                }
            } else {
                break;
            }
        }
    };
    let read_token = |pos: &mut usize| -> Option<&str> {
        skip_ws_and_comments(pos);
        let start = *pos;
        while *pos < bytes.len() && !bytes[*pos].is_ascii_whitespace() {
            *pos += 1;
        }
        if *pos == start {
            return None;
        }
        std::str::from_utf8(&bytes[start..*pos]).ok()
    };

    if read_token(&mut i)? != "P6" {
        return None;
    }
    let width: usize = read_token(&mut i)?.parse().ok()?;
    let height: usize = read_token(&mut i)?.parse().ok()?;
    let maxval: usize = read_token(&mut i)?.parse().ok()?;
    if width == 0 || height == 0 || maxval != 255 {
        return None;
    }
    // Single whitespace byte separates header from binary RGB payload
    if i >= bytes.len() || !bytes[i].is_ascii_whitespace() {
        return None;
    }
    i += 1;
    let needed = width.checked_mul(height)?.checked_mul(3)?;
    let rgb = bytes.get(i..i + needed)?;
    Some(egui::ColorImage::from_rgb([width, height], rgb))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_valid_ppm_p6_rgb_image() {
        let mut data = b"P6\n2 1\n255\n".to_vec();
        data.extend_from_slice(&[255, 0, 0, 0, 255, 0]);
        let img = parse_ppm_p6(&data).expect("valid ppm");
        assert_eq!(img.size, [2, 1]);
        assert_eq!(img.pixels[0], egui::Color32::from_rgb(255, 0, 0));
        assert_eq!(img.pixels[1], egui::Color32::from_rgb(0, 255, 0));
    }
}
