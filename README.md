# MiniC - leksička analiza

Nastavni projekat sa dva leksera: **match/consume** i **regex**.
GUI prikazuje tokene i boji kod prema izabranom lekseru.
Sintaksna, semantička analiza i generisanje imaju samo prazne metode i izbor `none`.
Nema Aritmetike, ANTLR-a ni izvršavanja programa.

## Pokretanje

Oba MiniC projekta koriste **JDK 21** i **Maven 3.9.11**.
Maven Wrapper sam preuzima Maven, pa zasebna instalacija Mavena nije potrebna.
Za prvo preuzimanje JDK-a i biblioteka potreban je internet.

1. U IntelliJ-u otvoriti `pom.xml` kao projekat.
2. Otvoriti `.sdkmanrc` i izabrati **Download JDK** za Eclipse Temurin 21.
   Ako nema ponuđenog dugmeta: **File > Project Structure > Project SDK >
   Download JDK**, verzija **21**. Novija ažuriranja JDK-a 21 takođe rade.
3. Sačekati da Maven učita biblioteke. Project SDK, Maven Importer i Maven
   Runner treba da koriste isti JDK 21 (opcija **Project JDK**).
4. Izabrati konfiguraciju **MiniC** i kliknuti **Run**. Konfiguracija
   **Install** pokreće Maven `install`, uključujući testove.

U terminalu IntelliJ-a može i:

```powershell
.\mvnw.cmd install
.\mvnw.cmd javafx:run
```

PowerShell skripta sama pronalazi JDK 21, uključujući IntelliJ preuzimanja:

```powershell
.\run.ps1 gui
.\run.ps1 test
.\run.ps1 cli
.\run.ps1 cli -Lexer regex
```

Skripta proverava `JAVA_HOME`, susedni folder `.tools`, IntelliJ folder
`.jdks` i uobičajene sistemske instalacije. Maven odbija pokretanje builda
sa drugom glavnom verzijom JDK-a i prikazuje poruku kako da se podesi JDK 21.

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
