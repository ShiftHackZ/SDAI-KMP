### 1. Install and verify the web UI on your computer

SDAI is the mobile client. AUTOMATIC1111 and its model files run on your computer or GPU server.

**Windows with an NVIDIA GPU**

1. Install Git and the Python version recommended in the [official installation instructions](https://github.com/AUTOMATIC1111/stable-diffusion-webui#installation-and-running). The documented automatic Windows installation uses Python 3.10.6 with **Add Python to PATH** enabled.
2. Open a terminal in the folder where you want the server and download the project:

   ```shell
   git clone https://github.com/AUTOMATIC1111/stable-diffusion-webui.git
   ```

3. Open the downloaded folder and run `webui-user.bat` as a normal user. Let its first-time dependency installation finish.
4. Open the address printed in the console. Keep that console open while using SDAI.

**Linux, AMD and Apple Silicon**

Use the appropriate hardware instructions from the [official setup wiki](https://github.com/AUTOMATIC1111/stable-diffusion-webui/wiki). Linux installations use `webui.sh` after installing the documented distribution dependencies. AMD and Apple Silicon need their own runtime instructions. Do not apply NVIDIA CUDA options to another GPU.

### 2. Install a checkpoint and generate in the web UI

Place a compatible checkpoint in the server's `models/Stable-diffusion` folder, select it in the web UI and generate an image there first. This establishes that the computer can load the model before adding a phone to the workflow.

Additional assets remain on the computer: LoRA in `models/Lora`, textual inversion in `embeddings` and hypernetworks in `models/hypernetworks`. The [feature guide](https://github.com/AUTOMATIC1111/stable-diffusion-webui/wiki/Features) explains supported asset types and prompt syntax. Installing an extension does not automatically expose all of its controls in SDAI.

### 3. Enable the API and LAN access

Stop the server, open its user launch file in a text editor and add the following arguments. Preserve any existing hardware arguments.

**Windows — `webui-user.bat`**

```bat
set COMMANDLINE_ARGS=--api --listen
```

**Linux — `webui-user.sh`**

```shell
export COMMANDLINE_ARGS="--api --listen"
```

Restart the server. `--api` enables the interface SDAI uses. `--listen` allows connections from other devices. The usual port is `7860`, unless you changed it with `--port`. These options are documented in the [command-line reference](https://github.com/AUTOMATIC1111/stable-diffusion-webui/wiki/Command-Line-Arguments-and-Settings).

On the computer, open `http://127.0.0.1:7860/docs`. The API documentation should list Stable Diffusion endpoints. The [upstream API guide](https://github.com/AUTOMATIC1111/stable-diffusion-webui/wiki/API) identifies this page as the reference for the installed server.

### 4. Find the address your phone can reach

1. Connect the computer and phone to the same trusted network.
2. Find the computer's local IPv4 address in its network settings, such as `192.168.1.10`.
3. Allow inbound access to the server's chosen TCP port through the computer's firewall on that network.
4. Open `http://192.168.1.10:7860/docs` in the phone's browser, replacing the example IP and port with yours.

If this page cannot load on the phone, resolve network access first. Guest Wi-Fi may isolate devices. `localhost` and `127.0.0.1` on the phone point back to the phone, not to your computer. `0.0.0.0` is a server listening address, not a destination to enter in SDAI.

### 5. Configure authentication and connect SDAI

For an API protected by a username and password, add `--api-auth username:password` to the server arguments and restart it. Choose your own credentials. The separate `--gradio-auth` setting protects the browser UI and is not a substitute for API authentication. See the [authentication flags](https://github.com/AUTOMATIC1111/stable-diffusion-webui/wiki/Command-Line-Arguments-and-Settings).

In SDAI:

1. Open **Configuration** and select **AUTOMATIC1111**.
2. Enter the server root, for example `http://192.168.1.10:7860`. Do not append `/docs` or `/sdapi/v1/txt2img`.
3. Choose **Anonymous** for an unprotected API, or **HTTP Basic** and enter the API username and password.
4. Leave **Demo mode** off when connecting to your real server, then tap **Connect**.
5. Choose the installed checkpoint, enter a prompt and tap **Imagine**. Start with a single image at the model's normal resolution.

Keep the server running while SDAI generates. For access away from home, use a private VPN or an authenticated HTTPS reverse proxy. Local HTTP is intended for a trusted LAN, and HTTP Basic credentials need HTTPS when sent over an untrusted connection.
