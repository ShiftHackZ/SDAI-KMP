### Create an API key

1. Sign in to the [OpenAI API platform](https://platform.openai.com/).
2. Select the API project you intend to use and open [API keys](https://platform.openai.com/api-keys).
3. Create a secret key for SDAI and copy the value when it is shown.
4. Check that the project can use the selected image model and has sufficient API billing access or credits.

The [official developer quickstart](https://developers.openai.com/api/docs/quickstart) explains API-key creation. The key belongs in SDAI's provider configuration. You do not need to install the OpenAI SDK or set up a terminal environment.

### Connect and generate

1. Open **Configuration → OpenAI**.
2. Paste the secret into **API key**. Do not include an `Authorization:` header or `Bearer` prefix.
3. Tap **Connect**.
4. Choose a supported image model and size in the generation form.
5. Write a prompt, start with one image and tap **Imagine**.

Use the [official image-generation guide](https://developers.openai.com/api/docs/guides/image-generation) to check model access, accepted sizes and service requirements. SDAI exposes the controls described on this page rather than every option in that guide.

An API key and a ChatGPT sign-in are separate configurations. If you intend to sign in with ChatGPT instead, use the [ChatGPT OAuth provider]({{ '/providers/chatgpt-oauth.html' | relative_url }}). For an authorization or quota error, check the API project and billing dashboard before resubmitting the image request.
