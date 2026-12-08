//! The one native entry point the Android app calls.
//!
//! The Kotlin side sends a JSON request and receives a JSON reply, so the JNI
//! surface is a single function and every behaviour stays in `litapp-core`
//! where it is testable on the host.

use jni::objects::{JClass, JString};
use jni::JNIEnv;
use litapp_core::api;

#[no_mangle]
pub extern "C" fn Java_com_litapp_core_Native_call<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    request: JString<'local>,
) -> JString<'local> {
    let request_text: String = match env.get_string(&request) {
        Ok(value) => value.into(),
        Err(error) => {
            return reply(&mut env, format!("{{\"error\":\"read request: {error}\"}}"));
        }
    };
    let response = std::panic::catch_unwind(|| api::dispatch(&request_text))
        .unwrap_or_else(|_| "{\"error\":\"core panic\"}".to_string());
    reply(&mut env, response)
}

fn reply<'local>(env: &mut JNIEnv<'local>, text: String) -> JString<'local> {
    match env.new_string(text) {
        Ok(value) => value,
        Err(_) => env
            .new_string("{\"error\":\"reply\"}")
            .expect("fallback reply string"),
    }
}
