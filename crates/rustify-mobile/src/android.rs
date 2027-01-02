//! Android JNI entrypoints for `io.github.abrammaged.rustify.RustifyBridge`.
//!
//! Initializes `ndk-context` (required by `cpal` AAudio), configures `rustify-core`'s
//! app-private data directory and time zone, and exposes the JSON command/snapshot API.

use crate::engine::{configure_platform, MobileEngine};
use jni::errors::ThrowRuntimeExAndDefault;
use jni::objects::{JClass, JObject, JString};
use jni::refs::{Global, Reference};
use jni::sys::jboolean;
use jni::{jni_sig, jni_str, EnvUnowned, JavaVM};
use std::path::PathBuf;
use std::sync::{Arc, OnceLock};

/// Keeps the Android `ApplicationContext` global ref alive for `ndk-context` (`cpal` AAudio)
/// for the lifetime of the process.
static APP_CONTEXT: OnceLock<Global<JObject<'static>>> = OnceLock::new();
/// Keeps the `RustifyBridge` class reference alive so the player thread can notify Kotlin
/// whenever transport state changes.
static BRIDGE_CLASS: OnceLock<(JavaVM, Global<JClass<'static>>)> = OnceLock::new();

#[no_mangle]
pub extern "system" fn Java_io_github_abrammaged_rustify_RustifyBridge_nativeInit<'local>(
    mut unowned_env: EnvUnowned<'local>,
    class: JClass<'local>,
    context: JObject<'local>,
    data_dir: JString<'local>,
    time_zone: JString<'local>,
    device_name: JString<'local>,
) -> jboolean {
    let outcome = unowned_env.with_env(|env| -> jni::errors::Result<jboolean> {
        let dir = data_dir.try_to_string(env)?;
        let tz = time_zone.try_to_string(env).ok();
        let dev_name = device_name.try_to_string(env).ok();

        if !context.is_null() && APP_CONTEXT.get().is_none() {
            let vm = env.get_java_vm()?;
            let global_ctx = env.new_global_ref(&context)?;
            if APP_CONTEXT.set(global_ctx).is_ok() {
                if let Some(held) = APP_CONTEXT.get() {
                    // SAFETY: `vm` and `held` remain valid for the process lifetime because
                    // `APP_CONTEXT` holds the global ref inside a static `OnceLock`.
                    unsafe {
                        ndk_context::initialize_android_context(
                            vm.get_raw().cast(),
                            held.as_raw().cast(),
                        );
                    }
                }
            }
        }

        if BRIDGE_CLASS.get().is_none() {
            let vm = env.get_java_vm()?;
            let global_class = env.new_global_ref(&class)?;
            let _ = BRIDGE_CLASS.set((vm, global_class));
        }

        MobileEngine::global().set_on_playback_change(Arc::new(|| {
            if let Some((vm, class)) = BRIDGE_CLASS.get() {
                let _ = vm.attach_current_thread(|env| -> jni::errors::Result<()> {
                    if env
                        .call_static_method(
                            class,
                            jni_str!("onNativePlaybackChanged"),
                            jni_sig!("()V"),
                            &[],
                        )
                        .is_err()
                    {
                        env.exception_clear();
                    }
                    Ok(())
                });
            }
        }));

        Ok(configure_platform(PathBuf::from(dir), tz, dev_name))
    });
    outcome.resolve::<ThrowRuntimeExAndDefault>()
}

#[no_mangle]
pub extern "system" fn Java_io_github_abrammaged_rustify_RustifyBridge_nativeInvoke<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    command_json: JString<'local>,
) -> JString<'local> {
    let outcome = unowned_env.with_env(|env| -> jni::errors::Result<JString<'local>> {
        let input = command_json.try_to_string(env)?;
        let out = MobileEngine::global().dispatch_json(&input);
        JString::from_str(env, &out)
    });
    outcome.resolve::<ThrowRuntimeExAndDefault>()
}

#[no_mangle]
pub extern "system" fn Java_io_github_abrammaged_rustify_RustifyBridge_nativeSnapshot<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
) -> JString<'local> {
    let outcome = unowned_env.with_env(|env| -> jni::errors::Result<JString<'local>> {
        let out = MobileEngine::global().snapshot_json();
        JString::from_str(env, &out)
    });
    outcome.resolve::<ThrowRuntimeExAndDefault>()
}
