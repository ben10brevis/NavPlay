//! Windows 11 DWM backdrop adapter.
//!
//! Mica is used as the primary-window foundation. rust-glass draws the actual
//! refractive Liquid Glass controls above it; DWM Mica is not a replacement
//! for the rust-glass renderer.

use rust_glass::winit::window::Window;

const DWMWA_SYSTEMBACKDROP_TYPE: u32 = 38;

#[derive(Clone, Copy, Debug, Eq, PartialEq)]
#[repr(i32)]
enum DwmSystemBackdrop {
    None = 1,
    MainWindow = 2,
    TransientWindow = 3,
    TabbedWindow = 4,
}

pub fn apply_mica_to_window(window: &Window) -> Result<(), String> {
    #[cfg(windows)]
    {
        use std::ffi::c_void;
        use rust_glass::winit::raw_window_handle::{HasWindowHandle, RawWindowHandle};

        let handle = window
            .window_handle()
            .map_err(|error| format!("Could not obtain native window handle: {error}"))?;

        let hwnd = match handle.as_raw() {
            RawWindowHandle::Win32(handle) => handle.hwnd.get() as *mut c_void,
            _ => return Err("The active window does not expose a Win32 HWND".into()),
        };

        let backdrop = DwmSystemBackdrop::MainWindow as i32;
        // SAFETY: hwnd comes from winit's live Win32 window handle. The DWM
        // API reads a pointer to a four-byte enum value for this attribute.
        let result = unsafe {
            DwmSetWindowAttribute(
                hwnd,
                DWMWA_SYSTEMBACKDROP_TYPE,
                (&backdrop as *const i32).cast(),
                std::mem::size_of::<i32>() as u32,
            )
        };

        if result >= 0 {
            Ok(())
        } else {
            Err(format!(
                "DwmSetWindowAttribute(DWMWA_SYSTEMBACKDROP_TYPE) failed: HRESULT 0x{:08X}. Windows 11 build 22621 or newer is required.",
                result as u32
            ))
        }
    }

    #[cfg(not(windows))]
    {
        let _ = window;
        Err("The native Mica adapter is available only on Windows.".into())
    }
}

#[cfg(windows)]
#[link(name = "dwmapi")]
unsafe extern "system" {
    fn DwmSetWindowAttribute(
        hwnd: *mut std::ffi::c_void,
        attribute: u32,
        value: *const std::ffi::c_void,
        value_size: u32,
    ) -> i32;
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn backdrop_enum_matches_windows_sdk_values() {
        assert_eq!(DwmSystemBackdrop::None as i32, 1);
        assert_eq!(DwmSystemBackdrop::MainWindow as i32, 2);
        assert_eq!(DwmSystemBackdrop::TransientWindow as i32, 3);
        assert_eq!(DwmSystemBackdrop::TabbedWindow as i32, 4);
    }

    #[test]
    fn system_backdrop_attribute_matches_windows_sdk() {
        assert_eq!(DWMWA_SYSTEMBACKDROP_TYPE, 38);
    }
}
