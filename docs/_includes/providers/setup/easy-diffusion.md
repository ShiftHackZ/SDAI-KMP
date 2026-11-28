### 1. Install a compatible Easy Diffusion server

SDAI's integration targets **Easy Diffusion v3 with SD 1.5**. Newer upstream engines and the server's other model families are not automatically supported by this integration.

Open the [official installation instructions](https://github.com/easydiffusion/easydiffusion#installation). The [v3.0.16 release](https://github.com/easydiffusion/easydiffusion/releases/tag/v3.0.16) provides Windows, Linux and Mac packages. Choose the package appropriate to your operating system and keep the SD 1.5 workflow:

- **Windows:** run the downloaded installer, then launch Easy Diffusion from its shortcut. Use an installation folder with a short path, such as `C:\\EasyDiffusion`.
- **Linux or macOS:** extract the package, open a terminal in its `easy-diffusion` folder and run `./start.sh`.
- Let dependency and model downloads finish. Keep the server window open while using SDAI.

Refer to the installation page for current host hardware requirements. The server computer, rather than the phone, needs the resources to load the model.

### 2. Add an SD 1.5 checkpoint

Use the bundled compatible model or copy your SD 1.5 `.ckpt` or `.safetensors` checkpoint into `models/stable-diffusion` inside the Easy Diffusion installation. If the checkpoint requires a matching YAML configuration, place it beside the model with the same base filename.

Refresh the model list in Easy Diffusion, select the checkpoint and generate an image in its browser UI before connecting SDAI. The [Custom Models guide](https://github.com/easydiffusion/easydiffusion/wiki/Custom-Models) explains model placement and reloading. Choose a model family supported by SDAI even if Easy Diffusion offers additional engines.

### 3. Enable sharing, save and restart

In Easy Diffusion's browser UI:

1. Open **Settings** and find **Share Easy Diffusion**.
2. Enable **Make Stable Diffusion available on your network**.
3. Keep the default **Network port** of `9000`, or note the port you choose.
4. Press **Save** and restart Easy Diffusion.
5. In **Settings → System Info**, find the server's network address.

These are the steps in the [official sharing guide](https://easydiffusion.github.io/docs/saving/sharing-your-instance/). Saving without restarting is insufficient for the new listener configuration.

For a headless installation, the [configuration reference](https://github.com/easydiffusion/easydiffusion/wiki/Config-settings) documents an alternative: create or update `config.yaml` in the **installation root**, preserving any existing settings:

```yaml
net:
  listen_port: 9000
  listen_to_network: true
```

Keep YAML indentation intact and restart after the change. Do not create a second `net` block if one already exists.

### 4. Open the server from the phone

Connect the phone to the same trusted LAN and open the network address from **System Info**, for example `http://192.168.1.10:9000`. Substitute the server's actual address and port. If it does not load:

- Check that sharing was enabled, saved and followed by a restart.
- Allow the chosen TCP port through the host firewall.
- Check whether guest Wi-Fi isolates devices.
- Use the computer's LAN IP. The phone's localhost is not the computer.

Easy Diffusion sharing allows reachable users to generate images and change settings. Share only within a trusted network or through a suitably protected private connection.

### 5. Connect and use SDAI

1. Open **Configuration → Easy Diffusion**.
2. Enter the server root, for example `http://192.168.1.10:9000`, without a browser-page or API path.
3. Tap **Connect** and choose the installed SD 1.5 checkpoint.
4. Write a prompt and start with one **512×512** image, then tap **Imagine**.
5. For image-to-image, choose an input image and adjust the available strength control before generating.

SDAI's Easy Diffusion form connects anonymously and does not provide username/password fields for a protected proxy. This integration uses DDIM and runs batches sequentially. Keep the server running, and check its console if a task fails after connection.
