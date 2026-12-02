# Tests Party XP Share 1.3.0

Vérifié par Claude Code (sans jeu) : compilation javac OK, 29 tests unitaires OK (19 anciens + 10 nouveaux :
sources d'équipe seules et mélangées, modes AUTO / TEAM_ONLY / OFF, opt-out, priorité horde > boss > global, préréglages).
API FTB Teams (`getTeamForPlayerID`, `isPartyTeam`, `getName`) vérifiée dans le jar 2001.3.2.

**À cocher en jeu par Yoann** (2 joueurs, A et B) :

## Groupe intégré
- [ ] 1. A : `/partyxp party create Test` puis `/partyxp party invite B` → B reçoit le message avec [Accept] [Decline] cliquables.
- [ ] 2. B clique [Accept] → les deux voient le message ; `/partyxp party info` liste les 2 membres (A chef).
- [ ] 3. A tue un zombie, B à côté sans frapper → B reçoit sa part (`team`).
- [ ] 4. L'invitation expire après 60 s (`/partyxp party accept` trop tard → « No pending invitation »).
- [ ] 5. A fait `/partyxp party leave` → B devient chef ; B fait leave → groupe supprimé.
- [ ] 6. `kick` refusé si on n'est pas chef ; accepté pour le chef.
- [ ] 7. Le groupe est toujours là après un redémarrage du serveur.

## /team vanilla
- [ ] 8. `/team add rouge`, `/team join rouge A B` (sans groupe intégré) → partage entre A et B comme en 3.
- [ ] 9. Mode AUTO : un 3e joueur (ou A sans équipe) qui tue → tout le monde partage, comme avant.

## Boss
- [ ] 10. Wither tué à deux, dégâts inégaux → parts égales, message `(boss · equal share)`.
- [ ] 11. Ender Dragon : pas de partage sauf si `orbSharing` est activé (normal, c'est écrit dans la description).

## Préréglages
- [ ] 12. `/partyxp preset list` décrit les 3 préréglages.
- [ ] 13. `/partyxp preset casual` → la liste des changements s'affiche (mode, minContribution, groupBonus, orbSharing, radius…) et le fichier de config est modifié.
- [ ] 14. `/partyxp preset fair` → retour aux valeurs par défaut.

## Stats
- [ ] 15. `/partyxp stats` après quelques kills partagés : XP reçue, XP cédée, kills partagés, top partenaires.
- [ ] 16. `/partyxp stats B` (op) marche même quand B est déconnecté ; `/partyxp stats reset all` remet à zéro.

## Opt-out
- [ ] 17. B : `/partyxp optout` → B ne reçoit plus rien ; ses kills gardent le drop vanilla ; `/partyxp` affiche « opted out ».
- [ ] 18. `/partyxp set allowOptOut false` → `/partyxp optout` refusé, et l'opt-out de B n'est plus appliqué.
- [ ] 19. B : `/partyxp optin` → partage normal.

## Général
- [ ] 20. `/partyxp` affiche la ligne Sources (intégrés / FTB Teams / /team) et le groupe du joueur.
- [ ] 21. Un monde qui avait la 1.2 garde `mode = "TEAM_ONLY"` dans le fichier ; les nouvelles clés sont ajoutées sans erreur.
