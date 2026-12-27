// The hero's names: as many lines as fit with the two sentences in one screen. Every two seconds they move up a line, the
// top line fades out and the next one fades in at the bottom; a name on a block list gets its marker as it lands. The
// names of the line that left go to the end, so the rest wraps as before and the list runs round.
const feed = document.querySelector('.feed');
const roll = feed?.firstElementChild;
const step = 600; // ms, as .roll.step in style.css
let shown = 3; // lines, as .feed in style.css until fit() runs

// Which line a name is on, from 0.
const line = () => parseFloat(getComputedStyle(roll).lineHeight);
const row = s => Math.round(s.offsetTop / line());

// The small viewport height (100svh): stays put while a phone's address bar comes and goes.
const screen = document.createElement('div');
screen.style.cssText = 'position:absolute;top:0;height:100vh;height:100svh;visibility:hidden;pointer-events:none';

// Lines for the screen less everything above the names and the sentence after them, with half a line to spare; repeats the
// names when there are too few to have one more line waiting below.
const fit = () => {
  const lh = line();
  const above = feed.getBoundingClientRect().top + scrollY;
  const after = feed.nextElementSibling.getBoundingClientRect().height;
  shown = Math.max(2, Math.floor((screen.offsetHeight - above - after - lh / 2) / lh));
  const names = [...roll.children];
  while (row(roll.lastElementChild) <= shown) names.forEach(s => roll.append(s.cloneNode(true), ' '));
  feed.style.height = shown * lh + 'px';
};

// Names below the window wait hidden and unmarked; the ones in it show.
const sort = () => {
  for (const s of roll.children) {
    const below = row(s) >= shown;
    s.classList.toggle('below', below);
    s.classList.toggle('new', below);
  }
};

// After the fonts, as the fallback font wraps differently.
if (roll) document.fonts.ready.then(() => {
  document.body.append(screen);
  fit();
  addEventListener('resize', fit);
  if (matchMedia('(prefers-reduced-motion: reduce)').matches) return;

  sort();
  addEventListener('resize', sort);

  // A step at a time: timers that fire late together (a tab back from the background) don't move the names twice.
  let moving = false;
  setInterval(() => {
    if (document.hidden || moving) return;

    moving = true;
    sort();
    const names = [...roll.children];
    const left = names.filter(s => row(s) === 0);
    left.forEach(s => s.classList.add('out'));
    names.filter(s => row(s) === shown).forEach(s => s.classList.remove('below'));
    roll.classList.add('step');

    setTimeout(() => {
      roll.classList.remove('step');
      left.forEach(s => {
        s.classList.replace('out', 'below');
        s.classList.add('new');
        roll.append(s, s.nextSibling); // with the space after it
      });
      moving = false;
      requestAnimationFrame(() => [...roll.children].filter(s => row(s) === shown - 1).forEach(s => s.classList.remove('new')));
    }, step);
  }, 2000);
});
