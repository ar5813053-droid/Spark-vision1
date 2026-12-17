# Limitations

- Physical verification still required; CI does not exercise WebView touch.
- Sites may still reject some injected input; diagnostic page is the ground-truth for “does touch arrive”.
- InputConnection availability depends on WebView focus state.
