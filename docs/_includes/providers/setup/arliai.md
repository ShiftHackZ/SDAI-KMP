### Get access and an API key

1. [Create an ArliAI account](https://www.arliai.com/signup) or [sign in](https://www.arliai.com/login).
2. Open the API-key controls in your signed-in account and obtain a key.
3. Check that the account can use image generation and the specific image model you want. Account settings can also apply parameter overrides.
4. Review the [official image-generation guide](https://www.arliai.com/docs/imggen?lang=en), which documents authentication, model access and account limits.

A text-only model or account entitlement does not establish image access. Use the image models exposed to your account and supported by SDAI's integration.

### Connect SDAI and generate

1. Open **Configuration → ArliAI**.
2. Paste the key into **API key**, without adding a `Bearer` prefix.
3. Tap **Connect** and select an available image model.
4. Set a size and generation options supported by that model, write a prompt and tap **Imagine**. Start with a single image.
5. For image-to-image, switch to the image generation form and select the input image.

SDAI sends the supported parameters through its ArliAI integration. Models using different upstream engines may interpret or restrict these parameters differently. Check the provider's model information if a control does not have the expected effect.

For an authentication or model-access failure, return to the account dashboard and verify the key and image-service entitlement. For rejected parameters, inspect both the model's supported options and any API-key parameter overrides. The [ArliAI quickstart](https://arliai.com/quick-start) provides further API examples.
