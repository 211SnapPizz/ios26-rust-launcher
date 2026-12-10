use jni::JNIEnv;
use jni::objects::{JClass, JString};
use jni::sys::jstring;
use serde::{Deserialize, Serialize};

#[derive(Serialize, Deserialize, Clone)]
pub struct AppItem {
    pub name: String,
    pub package_name: String,
    pub is_dock: bool,
}

#[derive(Serialize, Deserialize)]
pub struct Ios26LayoutConfig {
    pub pages: Vec<Vec<AppItem>>,
    pub dock_apps: Vec<AppItem>,
}

#[no_mangle]
pub extern "system" fn Java_com_example_iosrustlauncher_RustBridge_buildIos26Layout(
    mut env: JNIEnv,
    _class: JClass,
    apps_json: JString,
) -> jstring {
    let input: String = env.get_string(&apps_json).unwrap().into();
    let mut apps: Vec<AppItem> = serde_json::from_str(&input).unwrap_or_default();
    apps.sort_by(|a, b| a.name.to_lowercase().cmp(&b.name.to_lowercase()));

    let mut dock_apps = Vec::new();
    let mut grid_apps = Vec::new();

    for app in apps {
        if app.is_dock && dock_apps.len() < 4 {
            dock_apps.push(app);
        } else {
            grid_apps.push(app);
        }
    }

    let pages: Vec<Vec<AppItem>> = grid_apps.chunks(24).map(|c| c.to_vec()).collect();
    let config = Ios26LayoutConfig { pages, dock_apps };

    let output = serde_json::to_string(&config).unwrap_or_else(|_| "{}".to_string());
    env.new_string(output).unwrap().into_raw()
}
