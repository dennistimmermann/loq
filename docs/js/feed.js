// The hero's names: every two seconds they move up a line, the top line fades out and the next one fades in at the
// bottom; a name on a block list gets its marker as it lands. The names of the line that left go to the end, so the rest
// wraps as before and the list runs round.
const feed = document.querySelector('.feed');
const roll = feed?.firstElementChild;
const shown = 3;
const step = 600; // ms, as .roll.step in style.css

// Which line a name is on, from 0.
const row = s => Math.round(s.offsetTop / parseFloat(getComputedStyle(roll).lineHeight));

// Names below the window wait hidden and unmarked; the ones in it show.
const sort = () => {
  for (const s of roll.children) {
    const below = row(s) >= shown;
    s.classList.toggle('below', below);
    if (!below) s.classList.remove('new');
  }
};

// After the fonts, as the fallback font wraps differently.
if (roll && !matchMedia('(prefers-reduced-motion: reduce)').matches) document.fonts.ready.then(() => {
  for (const s of roll.children) if (row(s) >= shown) s.classList.add('new');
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
