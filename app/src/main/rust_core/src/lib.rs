use jni::objects::{JClass, JString};
use jni::sys::jstring;
use jni::JNIEnv;
use serde::{Deserialize, Serialize};
use std::collections::BTreeMap;

#[derive(Debug, Deserialize, Serialize, Clone)]
pub struct AppItem {
    pub name: String,
    pub package_name: String,
    #[serde(default)]
    pub is_dock: bool,
}

#[derive(Debug, Serialize)]
pub struct CategoryFolder {
    pub category_name: String,
    pub apps: Vec<AppItem>,
}

#[derive(Debug, Serialize)]
pub struct LauncherLayout {
    pub pages: Vec<Vec<AppItem>>,
    pub dock_apps: Vec<AppItem>,
    pub app_library: Vec<CategoryFolder>,
}

fn category_for(package_name: &str, app_name: &str) -> &'static str {
    let package = package_name.to_ascii_lowercase();
    let name = app_name.to_ascii_lowercase();

    if ["whatsapp", "telegram", "instagram", "facebook", "tiktok", "discord", "messenger"]
        .iter().any(|needle| package.contains(needle)) || name.contains("chat") {
        "Social"
    } else if ["game", "pubg", "mobilelegends", "roblox", "minecraft", "supercell"]
        .iter().any(|needle| package.contains(needle)) {
        "Games"
    } else if ["youtube", "spotify", "music", "gallery", "photos", "camera", "netflix"]
        .iter().any(|needle| package.contains(needle)) || name.contains("foto") {
        "Entertainment"
    } else if ["chrome", "browser", "chatgpt", "canva", "docs", "office"]
        .iter().any(|needle| package.contains(needle)) {
        "Productivity"
    } else {
        "Utilities"
    }
}

fn build_layout(mut apps: Vec<AppItem>) -> LauncherLayout {
    apps.sort_by(|a, b| a.name.to_lowercase().cmp(&b.name.to_lowercase()));

    let mut dock_apps = Vec::with_capacity(4);
    let mut grid_apps = Vec::with_capacity(apps.len());
    let mut categories: BTreeMap<&'static str, Vec<AppItem>> = BTreeMap::new();

    for app in apps {
        categories.entry(category_for(&app.package_name, &app.name))
            .or_default().push(app.clone());
        if app.is_dock && dock_apps.len() < 4 {
            dock_apps.push(app);
        } else {
            grid_apps.push(app);
        }
    }

    let pages = grid_apps.chunks(16).map(|chunk| chunk.to_vec()).collect();
    let mut app_library: Vec<CategoryFolder> = categories
        .into_iter()
        .map(|(category_name, apps)| CategoryFolder { category_name: category_name.to_string(), apps })
        .collect();
    app_library.sort_by(|a, b| b.apps.len().cmp(&a.apps.len()).then_with(|| a.category_name.cmp(&b.category_name)));

    LauncherLayout { pages, dock_apps, app_library }
}

#[no_mangle]
pub extern "system" fn Java_com_example_iosrustlauncher_RustBridge_buildIos26Layout(
    mut env: JNIEnv,
    _class: JClass,
    apps_json: JString,
) -> jstring {
    let input = match env.get_string(&apps_json) {
        Ok(value) => value.into(),
        Err(_) => "[]".to_string(),
    };
    let apps: Vec<AppItem> = serde_json::from_str(&input).unwrap_or_default();
    let output = serde_json::to_string(&build_layout(apps)).unwrap_or_else(|_| {
        "{\"pages\":[],\"dock_apps\":[],\"app_library\":[]}".to_string()
    });
    env.new_string(output).map(|value| value.into_raw()).unwrap_or(std::ptr::null_mut())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn pages_hold_at_most_sixteen_apps_and_dock_at_most_four() {
        let apps = (0..37).map(|i| AppItem {
            name: format!("App {i:02}"),
            package_name: format!("org.example.app{i}"),
            is_dock: i < 6,
        }).collect();
        let layout = build_layout(apps);
        assert_eq!(layout.dock_apps.len(), 4);
        assert_eq!(layout.pages.iter().map(Vec::len).collect::<Vec<_>>(), vec![16, 16, 1]);
    }
}
