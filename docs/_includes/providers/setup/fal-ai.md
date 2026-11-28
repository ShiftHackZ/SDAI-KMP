### Create a fal.ai key

1. Sign in to [fal.ai](https://fal.ai/) and select the personal or team account you want to use.
2. Open **Dashboard → [Keys](https://fal.ai/dashboard/keys)** and choose **Create Key**.
3. Give the key a recognizable name, such as SDAI. The **API** permission preset covers model calls.
4. Copy the complete key when it is displayed. fal does not show its secret again.
5. Check the account's billing and credit availability for model requests.

These steps and key permissions are described in [fal's authentication guide](https://fal.ai/docs/documentation/setting-up/authentication). Team keys belong to the selected team account. You do not need fal's SDK or a local environment variable to use the key in SDAI.

### Connect and generate

1. Open **Configuration → fal.ai** in SDAI.
2. Paste the complete value into **API key**, without adding the `Key` authorization scheme.
3. Tap **Connect**.
4. Choose one of the models supported by SDAI. Set a supported size, enter a prompt and tap **Imagine**.
5. For image-to-image, select a model that supports that operation, then provide an input image.

The [fal model documentation](https://fal.ai/docs/model-apis) covers the wider hosted catalog. SDAI's Alpha integration supports a subset, so a model advertised on fal's website is not automatically available in the app.

For failures, confirm the key's account, permissions, available credits and model access. A queued request may still be running, so check its state before submitting another copy.
