mod controller;
mod dao;
mod service;
mod view;

use controller::PosApp;
use eframe::egui;

fn main() -> eframe::Result {
    let options = eframe::NativeOptions {
        viewport: egui::ViewportBuilder::default()
            .with_title("BienestarPOS | Punto de Venta")
            .with_inner_size([1280.0, 800.0])
            .with_min_inner_size([1024.0, 680.0]),
        ..Default::default()
    };
    eframe::run_native(
        "BienestarPOS",
        options,
        Box::new(|_cc| Ok(Box::new(PosApp::new()))),
    )
}
