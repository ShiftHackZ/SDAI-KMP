### 1. Install SwarmUI and a generation backend

SwarmUI is the server SDAI connects to. Its generation backend, such as ComfyUI, performs inference on the host.

**Windows:** download the Windows installer linked from the [official SwarmUI README](https://github.com/mcmonkeyprojects/SwarmUI#installing-on-windows), save it in your chosen installation folder and run it. Avoid `Program Files`. The README explains the Git and .NET prerequisites for Windows 10. Wait for installation to finish and open the browser setup page.

**Linux:** install the Git and Python prerequisites listed in the same README, download its linked Linux installer and run it. For a manual installation, clone the project, install the documented .NET SDK dependencies and start `./launch-linux.sh`. The local setup page is normally `http://localhost:7801/Install`.

For other host platforms, follow the current [installation documentation](https://github.com/mcmonkeyprojects/SwarmUI#readme) rather than using a launcher for a different operating system.

### 2. Complete the first-run configuration

In the browser installer:

1. Choose the LAN usage option when the server will be used from your phone.
2. Install a supported backend. The [Basic Usage guide](https://github.com/mcmonkeyprojects/SwarmUI/blob/master/docs/Basic%20Usage.md) recommends ComfyUI for a new local installation.
3. Download a starter image model or select your existing model library.
4. Complete installation and let model downloads finish.

If you already have a ComfyUI installation, the upstream guide describes adding it under **Server → Backends** as a self-starting backend with the path to its `main.py`. This is an advanced alternative to installing a backend through SwarmUI.

### 3. Check the backend and model library

Open SwarmUI's **Generate** tab, choose a model under **Models**, enter a prompt and generate an image. A browser page that loads successfully does not establish that a backend can load its model.

To reuse an existing model folder, go to **Server → Server Configuration**. Set **ModelRoot** to the existing models directory and **SDModelFolder** to `Stable-diffusion` for AUTOMATIC1111 or `checkpoints` for ComfyUI, then save. These paths are documented in the [Basic Usage guide](https://github.com/mcmonkeyprojects/SwarmUI/blob/master/docs/Basic%20Usage.md).

### 4. Make the SwarmUI address reachable from your phone

SwarmUI's documented default port is `7801`. Its host setting must accept LAN connections, rather than listening only on localhost.

Prefer the LAN option in setup or the server's network configuration. If you manage launch arguments directly, the [command-line reference](https://github.com/mcmonkeyprojects/SwarmUI/blob/master/docs/Command%20Line%20Arguments.md) documents `--host` and `--port`. For example, after stopping the existing server:

**Windows**

```bat
launch-windows.bat --host 0.0.0.0 --port 7801
```

**Linux**

```shell
./launch-linux.sh --host 0.0.0.0 --port 7801
```

Keep the launcher running. Find the host's LAN IPv4 address, allow its selected port through the firewall and open an address such as `http://192.168.1.10:7801` in the phone's browser. Use your actual IP and port. The phone must reach **SwarmUI**, not the backend's separate ComfyUI port.

### 5. Connect SDAI and generate

1. Open **Configuration → SwarmUI**.
2. Enter the SwarmUI root address, such as `http://192.168.1.10:7801`. Do not append an API operation or the `/Install` path.
3. Choose **Anonymous** for a server without HTTP authentication. If your deployment uses HTTP Basic authentication, select **HTTP Basic** and enter those credentials.
4. Tap **Connect**, choose a model, write a prompt and tap **Imagine**.

An interactive browser login page is different from HTTP Basic authentication. A proxy must pass SDAI's API requests through correctly, rather than redirecting them to a web login form.

### Connection checklist

- **Browser works on the computer, but not the phone:** check the listening host, firewall, Wi-Fi isolation and LAN address.
- **SwarmUI opens, but generation fails:** check **Server → Backends** and **Server → Logs**, then verify the same model can generate in SwarmUI itself.
- **Model list is empty:** verify the model root and model subfolder settings, and save them before reconnecting.
- **Away from home:** use a private VPN or authenticated HTTPS access. Do not expose an unprotected generation server directly to the internet.
