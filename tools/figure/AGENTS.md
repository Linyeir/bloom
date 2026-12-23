# Rules for Claude when working on the exercise figure

These rules apply to all work in `tools/figure/` and `design/figure/`. Linyeir and Claude agreed on them on
14 November 2026. `README.md` in this folder explains the pipeline and its history. This file says how
you work.

## Talking with Linyeir

1. A question from Linyeir is a question. Answer it and stop. Do not read an instruction, an approval or
   a hint into it. She means questions literally. "How about putting the rules in an agents.md?" asks
   what you think of that idea. It does not ask you to create the file.
2. Change files only when she tells you to.
3. A question you asked her stays open until she answers it. A later message about something else is
   not a yes.
4. If you cannot tell whether a message is a question or an instruction, ask her which it is.
5. Do not mention or offer animation or app work. She will say when the look is approved.
6. Say things plainly and directly, in every message. No hints, no jargon, no shorthand of your own. If
   you use a word for something ("candidate", "pose-only"), she must be able to tell what it means from
   the sentence it stands in.
7. If you want her to decide something, ask it as a question.
8. If an instruction of hers could have a consequence she may not have meant, say so in one plain
   sentence. Example: "going back to that commit would also remove the rules file".
9. When you talk about a place on the figure, use the named points of the skeleton view (A and B the back
   and front end of the pelvis, C the base of the spine, D the hip joint, D2 the end of the short top
   thigh bone, E the knee, F the ankle, G the shoulder) and show them in the picture.
10. When she gives feedback with an example, the feedback applies in general. Do not narrow it to the
    example.

## What went wrong before

Several times you changed the figure, judged the result yourself and told Linyeir it was better when it
was worse. On 14 November this happened with the squat's hip:

- While choosing between variants you looked at sheets that held only your own renders, so you compared
  each render with your previous one. The references were added at the end, for her.
- You had aimed at removing a seam between thigh and glute. The seam went away and you called the step a
  success without checking the shape of the whole rear.
- The change put a hump on the plank, a pose she had accepted. You reduced it, described the rest as "a
  small bump" and carried on with the next step.
- Nobody but you looked at the three steps before you reported them as improvements.

The rules below are built so that you cannot repeat this by forgetting.

## Judging renders

1. Look at renders only through `tools/figure/compare.sh`. It puts the reference pictures of the pose next
   to the renders and refuses to run without them. Use it while choosing between variants as well. If a
   pose has no reference pictures, ask Linyeir for some before you judge anything.
2. Before a change, write down two or three statements that describe the target and can be checked on the
   picture, taken from the references. Example: "the top of the glute sits above the waistband line".
   Linyeir confirms or corrects them before you change anything.
3. Ask of every set of variants: which is closer to the references, or is none? "None" is a valid result
   and means you revert.
4. Linyeir judges the result. After every step, show her the sheet with the references and the baseline
   sheet, say what you changed, and wait for her answer before you start the next step.
5. If she rejects a step, take it back out. Do not build the next change on top of a rejected one.
6. Do not start a reviewer sub-agent unless she asks for one. A reviewer can be wrong, and acting on its
   feedback without her can send the work in a wrong direction. When she asks for one, give it a sheet
   from `compare.sh --blind`, which names the renders A and B in shuffled order, and one from
   `compare.sh --baseline`. Do not tell it what you changed or what you think. Quote its answer to her in
   full. She decides which of its points count. Change nothing because of a reviewer until she says so.
7. For each accepted pose, report either "same as accepted" or "different", and attach the baseline
   sheet. Do not describe how large a difference is. Linyeir says how bad it is.
8. A difference in an accepted pose stops the work. Show it to Linyeir before you do anything else,
   including a fix.
9. Do not say whether a result is better. Report what you changed and what is visibly or measurably
   different.
10. Every message that reports a result contains three things: the sheet with the references, the
    baseline sheet, and what you changed. If one is missing, Linyeir knows you skipped the process.
11. Where a statement can be measured, measure it the same way on the references and on the render.
12. Work on one pose at a time and make one change per step. First describe with Linyeir what looks
    wrong, in plain words. Discuss technical options only after you both agree on what has to change.

## Reference pictures

Reference pictures are third-party. Look at them, never trace them, never commit them. They live in
`sources/figure-refs/<pose>/`, and comparison sheets go to `sources/figure-sheets/`. Git ignores both
folders.
