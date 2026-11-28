### Prepare device-code sign-in

This source signs in directly inside SDAI. You do not need an API key, a desktop credential file or an external proxy.

Your account must permit device-code authorization and have access to image generation. OpenAI's [authentication documentation](https://developers.openai.com/codex/auth/) describes device-code access and the account or workspace settings that can control it. This SDAI integration uses an unofficial image backend and is marked Beta.

### Sign in and connect

1. Open **Configuration → ChatGPT OAuth** in SDAI.
2. Tap **Sign in with ChatGPT**. SDAI displays a one-time code.
3. Tap **Open the sign-in page** and complete the login at `https://auth.openai.com/codex/device`. Enter only the code from the sign-in you just started.
4. Approve the intended account, return to SDAI and let authorization complete.
5. Tap **Connect**.

Keep SDAI open or return promptly. Codes expire after fifteen minutes. If the code expires, start a new sign-in rather than reusing it.

### Make the first request

Write a prompt, select supported dimensions and generate one image with `gpt-image-2`. Model access and accepted output dimensions are controlled by the service. The controls omitted by this integration remain unavailable even when your account can use other ChatGPT features.

Use **Sign out** in provider configuration to remove the local session. If session data cannot be read, unlock the device and retry. Use **Reset local session** for corrupt stored data, then sign in again. See the [full SDAI sign-in reference]({{ '/openai-oauth.html' | relative_url }}) for session behavior and specific errors.
