// The hero's names: every two seconds the list moves up a line, the top name leaves and the next one comes in at the
// bottom; a name on a block list gets its marker as it lands. The left name goes to the end, so the list runs round.
const feed = document.querySelector('.feed');
const shown = 4;
const step = 600; // ms, as .feed.step in style.css

if (feed && !matchMedia('(prefers-reduced-motion: reduce)').matches) {
  [...feed.children].slice(shown).forEach(li => li.classList.add('new'));
  setInterval(() => {
    if (document.hidden) return;

    feed.classList.add('step');
    setTimeout(() => {
      feed.classList.remove('step');
      const left = feed.firstElementChild;
      left.classList.add('new');
      feed.append(left);
      requestAnimationFrame(() => feed.children[shown - 1].classList.remove('new'));
    }, step);
  }, 2000);
}
