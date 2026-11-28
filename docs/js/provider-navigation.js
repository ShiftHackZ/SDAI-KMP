(() => {
  "use strict";

  const nav = document.querySelector(".provider-toc");
  if (!nav) return;
  const rail = nav.querySelector(".provider-toc-links");
  const header = document.querySelector(".site-header");
  const links = [...nav.querySelectorAll('a[href^="#"]')];
  const sections = links.map((link) =>
    document.getElementById(link.hash.slice(1)),
  );
  const root = document.documentElement;
  const shouldReduceMotion = matchMedia("(prefers-reduced-motion: reduce)");
  let activeIndex = -1;
  let frame = null;

  const update = () => {
    frame = null;
    const offset =
      header.getBoundingClientRect().height +
      nav.getBoundingClientRect().height +
      32;
    let index = 0;
    sections.forEach((section, candidate) => {
      if (section.getBoundingClientRect().top <= offset + 1) index = candidate;
    });
    if (scrollY + innerHeight >= root.scrollHeight - 2)
      index = sections.length - 1;
    if (index === activeIndex) return;
    activeIndex = index;
    links.forEach((link, candidate) => {
      if (candidate === index) link.setAttribute("aria-current", "location");
      else link.removeAttribute("aria-current");
    });
    const bounds = rail.getBoundingClientRect();
    const selected = links[index].getBoundingClientRect();
    const delta =
      selected.left < bounds.left
        ? selected.left - bounds.left
        : selected.right > bounds.right
          ? selected.right - bounds.right
          : 0;
    if (delta)
      rail.scrollBy({
        left: delta,
        behavior: shouldReduceMotion.matches ? "instant" : "smooth",
      });
  };

  const schedule = () => {
    if (frame === null) frame = requestAnimationFrame(update);
  };
  const resize = () => {
    root.style.scrollPaddingTop = `${header.getBoundingClientRect().height}px`;
    root.style.setProperty(
      "--provider-header-height",
      `${header.getBoundingClientRect().height}px`,
    );
    root.style.setProperty(
      "--provider-toc-height",
      `${nav.getBoundingClientRect().height}px`,
    );
    schedule();
  };
  const observer = new ResizeObserver(resize);
  observer.observe(header);
  observer.observe(nav);
  addEventListener("scroll", schedule, { passive: true });
  addEventListener("hashchange", schedule);
  addEventListener("load", schedule);
  resize();
})();
