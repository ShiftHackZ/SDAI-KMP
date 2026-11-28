### 1. Choose an image-capable server

An OpenAI-compatible **chat** server is not sufficient. SDAI needs the [Images generation API](https://developers.openai.com/api/reference/resources/images): the server must accept an image model ID, prompt and image size, then return base64 image data or a downloadable image URL.

Use your server's own installation guide and confirm it supports `POST /v1/images/generations`, not only chat completions. SDAI does not install or run the server on your phone.

### 2. Example: prepare LocalAI for image generation

[LocalAI's quickstart](https://localai.io/docs/start/quickstart/) offers desktop installers and server/container installation options. Install the version appropriate to the host and start its server. The default port is `8080`.

1. Open LocalAI on the host at `http://localhost:8080`.
2. In **Models → Explore**, install an **image-generation** model that fits the host. A chat or image-understanding model cannot generate images.
3. Follow the [LocalAI image-generation guide](https://localai.io/docs/models/capabilities/vision/image-generation/) for the chosen backend. For example, the documented gallery includes `flux.1-dev-ggml`. Its hardware and memory requirements still apply.
4. Note the installed model's exact name. That is the ID you will enter in SDAI.
5. Complete a generation using LocalAI's documented image workflow before adding the mobile client.

LocalAI's API can listen beyond localhost. Configure authentication before sharing it. Its quickstart documents API keys and user authentication. Copy the API credential intended for client requests, not an account password.

### 3. Determine the complete API prefix

For a LocalAI host at `192.168.1.10`, the SDAI prefix would usually be:

```text
http://192.168.1.10:8080/v1
```

For a server behind a reverse proxy, preserve its path:

```text
https://images.example.com/proxy/v1
```

The port, prefix and model ID must match your deployment. SDAI appends `models` for its connection check and `images/generations` when generating. It does **not** add `/v1` for you. Do not paste a URL ending in `/images/generations` into the prefix field.

Allow the server's port through its firewall and check its address from the phone. Use the host's LAN address rather than the phone's localhost. Use HTTPS or a private VPN for access outside a trusted LAN.

### 4. Connect SDAI and request an image

1. Open **Configuration → OpenAI-compatible**.
2. Paste the complete API prefix.
3. Enter the server's bearer API key. Leave the field empty only if the deployment intentionally accepts unauthenticated requests.
4. Tap **Connect**.
5. Enter the exact image model ID and a size supported by that model.
6. Write a prompt and tap **Imagine**. Start with a single image. SDAI executes larger batches as separate, sequential requests.

A successful models check does not prove that a chat-only deployment supports images. Conversely, a server whose model-list route returns 404 or 405 can be saved as unverified, but still needs a working image-generation route.

### 5. External ChatGPT proxies

A proxy is optional. For direct sign-in inside SDAI, choose the separate [ChatGPT OAuth provider]({{ '/providers/chatgpt-oauth.html' | relative_url }}).

If you use an external project such as [openai-oauth](https://github.com/EvanZhouDev/openai-oauth), follow that project's current installation and authentication documentation on the server. Its CLI documents host/port configuration, but the deployed version must also implement the Images generation route. Model names or an OpenAI-compatible label alone do not establish that capability.

Keep the [detailed SDAI compatibility reference]({{ '/openai-compatible.html' | relative_url }}) available when checking unverified connections, response formats and unsupported generation controls.
