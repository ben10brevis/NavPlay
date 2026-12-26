mod windows_backdrop;

use rust_glass::prelude::*;

struct NavPlayDesktopPreview {
    backdrop_status: String,
}

impl App for NavPlayDesktopPreview {
    fn window_created(&mut self, window: &rust_glass::winit::window::Window) {
        self.backdrop_status = match windows_backdrop::apply_mica_to_window(window) {
            Ok(()) => "Windows 11 Mica backdrop: active".into(),
            Err(error) => format!("Windows backdrop fallback: {error}"),
        };
    }

    fn update(&mut self, ctx: &mut Context, _: &FrameInfo) {
        let screen = ctx.screen;
        // Keep a rich scene behind the glass so the renderer has real color
        // and luminance information to refract.
        ctx.background().gradient(
            screen.expand(64.0),
            0.0,
            Color::INDIGO,
            Color::ORANGE,
            vec2(0.5, 0.5),
        );

        let panel = screen.shrink(32.0);
        Panel::new("navplay-rust-preview", panel)
            .padding(28.0)
            .show(ctx, |ui| {
                ui.heading("NavPlay Desktop");
                ui.caption("Experimental Rust + rust-glass renderer");
                ui.caption("This preview validates the new native desktop rendering stack.");
                ui.caption(&self.backdrop_status);
                ui.caption("The existing Compose Desktop application remains the production app until feature parity is proven.");
            });
    }
}

fn main() -> Result<(), String> {
    let options = Options {
        title: "NavPlay Desktop — Rust Glass Preview".into(),
        size: (1280.0, 800.0),
        vsync: true,
        low_power: true,
        ..Options::default()
    };

    run(
        options,
        NavPlayDesktopPreview {
            backdrop_status: "Windows backdrop: waiting for native window".into(),
        },
    )
}
