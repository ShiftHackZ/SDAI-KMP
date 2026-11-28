### Get a Stability AI API key

1. Create or sign in to your [Stability AI platform account](https://platform.stability.ai/).
2. Open the dashboard's [API Keys page](https://platform.stability.ai/dashboard/api-keys) and obtain a key.
3. Check your API credit balance and access to the image service you want to use.

The [official getting-started guide](https://docs.stability.ai/getting-started) links the key and billing pages and explains how API credits are used. You do not need to download a Stable Diffusion checkpoint to your phone for this hosted provider.

### Connect SDAI and generate

1. Choose **Configuration → Stability AI**.
2. Paste the key into **API key**, without an `Authorization:` or `Bearer` prefix.
3. Tap **Connect**, then select an engine available in SDAI.
4. Choose a supported image size, enter a prompt and tap **Imagine**. Begin with one image.
5. To generate from an image, open the image generation form, choose an input image and use an engine that supports that operation.

Stability AI's current platform also offers services beyond the engine-based API consumed by this SDAI source. An API key does not make every newer platform feature available inside SDAI. Use the models and controls actually offered by the app.

If a request fails after the connection succeeds, check remaining credits, engine availability and accepted dimensions. Do not assume a connection check reserves credits or guarantees model access for later requests.
