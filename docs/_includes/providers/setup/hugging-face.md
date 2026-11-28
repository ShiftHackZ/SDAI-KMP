### Create a Hugging Face access token

1. Sign in to [Hugging Face](https://huggingface.co/login), then open **Settings → [Access Tokens](https://huggingface.co/settings/tokens)**.
2. Create a token specifically for SDAI. Hugging Face recommends fine-grained tokens so access can be limited to the resources an application needs.
3. Enable the inference permission required by the hosted service. The [text-to-image API documentation](https://huggingface.co/docs/inference-providers/tasks/text-to-image) specifies **Inference Providers** permission. Allow access to any selected private or gated model as needed.
4. Copy the token value. If the model requires accepting a license or requesting access, complete that on its model page using the same account.

The [official token guide](https://huggingface.co/docs/hub/security-tokens) explains creating, managing and revoking tokens. A token's permissions and the account's access are both required.

### Connect SDAI

1. Open **Configuration → Hugging Face**.
2. Paste the token into **API key**, without adding a `Bearer` prefix.
3. Tap **Connect**, then choose a model available in SDAI's model list.
4. Start with a single text-to-image request using the model's supported dimensions. Write a prompt and tap **Imagine**.
5. Use image-to-image only with a model and hosted endpoint that support that task.

SDAI's Hugging Face source uses its supported inference endpoint. It does not automatically expose every third-party provider listed in Hugging Face's broader catalog. If the token validates but generation fails, check the model's hosted availability, task support, gated access and account inference credits before changing the token.
