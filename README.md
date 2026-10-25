# MiniC - leksička analiza

Nastavni projekat sa dva leksera: **match/consume** i **regex**.
GUI prikazuje tokene i boji kod prema izabranom lekseru.
Sintaksna, semantička analiza i generisanje imaju samo prazne metode i izbor `none`.
Nema Aritmetike, ANTLR-a ni izvršavanja programa.

## Pokretanje

Potrebni su JDK 21 i Maven. U IntelliJ-u otvoriti ovaj folder kao Maven
projekat i pokrenuti cilj `javafx:run`.

```powershell
.\run.ps1 gui
.\run.ps1 test
.\run.ps1 cli
.\run.ps1 cli -Lexer regex
```

Skripta koristi alate iz susednog foldera `.tools` ako postoje, inače
sistemske JDK i Maven instalacije. Direktno: `mvn test` i `mvn javafx:run`.

## Kod

- `raf.pp.Main` - pokretanje GUI-ja ili komandne linije.
- `raf.pp.minic.lexer.Token` - vrste tokena, tekst, red i kolona.
- `raf.pp.minic.lexer.Lexers` - oba leksera i tolerantni režim za bojenje.
- `raf.pp.minic.MiniC` - izbor leksera, primeri i bojenje.
- `raf.pp.workbench` - GUI i interfejs sa praznim kasnijim fazama.

Oba leksera su u polaznoj verziji, bez rešenja zadataka sa časa.
Podržavaju celobrojne i jednolinijske string literale, identifikatore,
ključne reči, operatore i komentare. Stringovi nemaju escape sekvence.

Rešenja se objavljuju zasebno kao dva fajla: `Lexers.java` i `Token.java`.
Za isprobavanje rešenja zameniti istoimene fajlove u `src/main/java/raf/pp/minic/lexer`.

`Učitaj primer` nudi osnovni program, stringove, nepoznat znak, program bez
tačke i zareza. Program bez tačke i zareza daje tokene
bez sintaksne greške, jer sintaksna analiza nije implementirana.

Token čuva tekst literala. Ovaj projekat ne računa izraze i ne izvršava kod.
