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
            return reply(&mut env, error_json(format!("read request: {error}")));
        }
    };
    let response = std::panic::catch_unwind(|| api::dispatch(&request_text))
        .unwrap_or_else(|_| error_json("core panic"));
    reply(&mut env, response)
}

fn error_json(message: impl Into<String>) -> String {
    let message = message.into();
    api::error_reply(&message)
}

fn reply<'local>(env: &mut JNIEnv<'local>, text: String) -> JString<'local> {
    env.new_string(text).unwrap_or_default()
}

#[cfg(test)]
mod tests {
    use super::error_json;

    #[test]
    fn error_json_escapes_quotes_and_control_characters() {
        assert_eq!(
            error_json("read request: quote \" slash \\ line\nnext"),
            "{\"error\":\"read request: quote \\\" slash \\\\ line\\nnext\"}"
        );
    }
}
