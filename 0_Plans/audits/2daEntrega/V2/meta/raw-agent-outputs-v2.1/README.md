Raw outputs of the V2.1 gap-closing pass — 4 agents in parallel covering webapp files that V2 didn't reach:

- `controllers.md` — 17 controllers + advices + GlobalExceptionHandler + CurrentUserAdvice (CTRL-1..CTRL-27)
- `forms-validators.md` — 23 forms + 15 annotations + 15 validators + groups (FORM-1..FORM-14, VAL-1..VAL-14, ANN-1..ANN-2, CC-1..CC-5)
- `views-tags.md` — 23 JSPs + 30+ tags (V-1..V-39, renumbered in the addendum)
- `auth-dto-binding-util.md` — `webapp/{auth,binding,dto,exception,util}` (AUTH-1..AUTH-4, BIND-1..BIND-2, DTO-1..DTO-5, EXC-1..EXC-3, UTIL-1..UTIL-5)

These were consolidated into the ADENDA section of `TODO_2daEntrega.md` after de-duplication against V2 findings and validation by re-reading the cited code.
