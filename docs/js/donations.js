(() => {
  const status = document.querySelector("[data-donation-copy-status]");
  if (!status) return;
  document.querySelectorAll("[data-copy-address]").forEach((button) => {
    button.addEventListener("click", async () => {
      try {
        await navigator.clipboard.writeText(button.dataset.copyAddress);
        button.querySelector("[data-copy-label]").textContent =
          "Address copied";
        button
          .querySelector("[data-copy-icon]")
          .setAttribute("d", "M5 12l4 4L19 6");
        status.textContent =
          "Address copied. Choose the matching network in your wallet.";
      } catch {
        button.querySelector("[data-copy-label]").textContent =
          "Select the address above";
        button
          .querySelector("[data-copy-icon]")
          .setAttribute("d", "M9 9h11v11H9z M5 15H3V3h12v2");
        status.textContent =
          "Could not copy automatically. Select and copy the address shown on the card.";
      }
    });
  });
})();
