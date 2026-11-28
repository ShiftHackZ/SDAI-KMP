(() => {
  "use strict";

  const safeUrl = (value) => {
    if (typeof value !== "string") return null;
    try {
      const url = new URL(value);
      return ["https:", "http:"].includes(url.protocol) ? url.href : null;
    } catch {
      return null;
    }
  };

  // Match the model and download symbols used by the app's local model rows.
  const icon = (type) => {
    const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
    svg.setAttribute("viewBox", "0 0 24 24");
    svg.setAttribute("aria-hidden", "true");
    svg.setAttribute("fill", "currentColor");
    const path = document.createElementNS("http://www.w3.org/2000/svg", "path");
    path.setAttribute(
      "d",
      type === "download"
        ? "M19 9h-4V3H9v6H5l7 7 7-7zM5 18v2h14v-2H5z"
        : "M19 9l1.25-2.75L23 5l-2.75-1.25L19 1l-1.25 2.75L15 5l2.75 1.25L19 9zM11.5 9.5L9 4 6.5 9.5 1 12l5.5 2.5L9 20l2.5-5.5L17 12l-5.5-2.5zM19 15l-1.25 2.75L15 19l2.75 1.25L19 23l1.25-2.75L23 19l-2.75-1.25L19 15z",
    );
    svg.append(path);
    return svg;
  };

  document.querySelectorAll("[data-model-catalog]").forEach(async (root) => {
    const status = root.querySelector("[data-catalog-status]");
    const list = root.querySelector("[data-catalog-models]");
    try {
      const response = await fetch(root.dataset.modelCatalog, {
        cache: "no-cache",
        signal: AbortSignal.timeout(20000),
      });
      if (!response.ok) throw new Error("Catalog unavailable");
      const models = await response.json();
      if (!Array.isArray(models)) throw new Error("Invalid catalog");
      const cards = models.map((model) => {
        if (typeof model.name !== "string" || !Array.isArray(model.sources)) {
          throw new Error("Invalid model");
        }
        const card = document.createElement("article");
        card.className = "provider-model";
        const row = document.createElement("div");
        row.className = "provider-model-row";
        const emblem = document.createElement("span");
        emblem.className = "provider-model-icon";
        emblem.append(icon("model"));
        const copy = document.createElement("div");
        copy.className = "provider-model-copy";
        const title = document.createElement("h3");
        title.textContent = model.name;
        const size = document.createElement("p");
        size.textContent =
          typeof model.size === "string" ? model.size : "Size not listed";
        copy.append(title, size);
        row.append(emblem, copy);
        const sources = model.sources.map(safeUrl).filter(Boolean);
        if (sources.length) {
          const download = document.createElement("a");
          download.className = "provider-model-download";
          download.href = sources[0];
          download.title = `Download ${model.name}`;
          download.setAttribute("aria-label", `Download ${model.name}`);
          download.append(icon("download"));
          row.append(download);
        } else {
          const unavailable = document.createElement("p");
          unavailable.textContent = "Download unavailable";
          copy.append(unavailable);
        }
        card.append(row);
        const source = safeUrl(model.metadata?.src);
        if (source || sources.length > 1) {
          const links = document.createElement("div");
          links.className = "provider-model-links";
          if (source) {
            const link = document.createElement("a");
            link.href = source;
            link.textContent = "Source model ↗";
            links.append(link);
          }
          sources.slice(1).forEach((url, index) => {
            const link = document.createElement("a");
            link.href = url;
            link.textContent = `Download mirror ${index + 2}`;
            links.append(link);
          });
          card.append(links);
        }
        return card;
      });
      list.replaceChildren(...cards);
      status.textContent = models.length
        ? ""
        : "No models are currently listed.";
      status.hidden = models.length > 0;
    } catch {
      status.textContent =
        "The model catalog could not be loaded. Check your connection and reload the page, or open the model catalog above.";
    }
  });
})();
