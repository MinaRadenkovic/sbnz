# Sistem za automatizovano knjiženje i finansijsku procenu transakcija (SBNZ)

Ekspertni sistem razvijen u **Java 17 + Spring Boot + Drools 8.34** za automatsku validaciju, klasifikaciju, predlog knjiženja, finansijsku agregaciju i CEP detekciju rizičnih obrazaca nad finansijskim transakcijama.

## Struktura projekta

Projekat je organizovan u tri Maven modula:

- **`model`** — domenski model (činjenice):
  - `Transaction` (ulazna i izvedena polja, upozorenja i objašnjenja)
  - `FinancialSummary` (ukupni prihodi, rashodi, rezultat, finansijsko stanje, bilansi po kategorijama i CEP upozorenja)
- **`kjar`** — baza znanja (Drools):
  - `META-INF/kmodule.xml` (`eventProcessingMode="stream"`, stateful sesija `ksession-rules`)
  - `rules/transaction-rules.drl` (Podsistem 1: validacija, klasifikacija, proširena analiza i knjiženje; Podsistem 2: `accumulate` agregacija po svih 7 kategorija, analiza rezultata i CEP pravila nad `TransactionStream`)
- **`service`** — Spring Boot aplikacija i Web interfejs:
  - `ServiceApplication` — inicijalizuje `KieContainer`
  - `TransactionProcessor` — dvofazno pokretanje Drools sesije (Faza 1: obrada i agregacija; Faza 2: CEP nad `TransactionStream`)
  - `TransactionStoreService` — in-memory skladište koje se pri pokretanju automatski puni sa 10 početnih transakcija (svih 9 tipova i svih 7 kategorija)
  - `TransactionController` — REST API (`/api/state`, `/api/transactions`, `/api/transactions/reset`, `/api/process`)
  - `ConsoleRunner` — opcioni interaktivni konzolni unos (`@Profile("console")`)
  - `src/main/resources/static/` — Web interfejs (`index.html`, `app.js`, `styles.css`)

## Kako pokrenuti

### 1. Testovi
Iz korenskog direktorijuma projekta:
```powershell
mvn test
```

### 2. Web aplikacija (podrazumevani režim)
```powershell
mvn -pl service -am spring-boot:run
```
Zatim otvori u pretraživaču: `http://localhost:8080`

Pri pokretanju aplikacija automatski učitava 10 početnih transakcija (pokrivaju `prihod`, `rashod`, `kredit`, `porez`, `donacija`, `pozajmica`, `povracaj`) i prikazuje već izvedene zaključke, knjiženja i bilanse po kategorijama.

### 3. Konzolni režim (opciono)
```powershell
mvn -pl service -am spring-boot:run "-Dspring-boot.run.profiles=console"
```

## REST API

| Metoda | Ruta | Opis |
|---|---|---|
| `GET` | `/api/state` | Vraća trenutnu istoriju transakcija i obrađen `FinancialSummary` |
| `POST` | `/api/transactions` | Dodaje novu transakciju, ponovo obrađuje celu istoriju kroz Drools i vraća rezultat |
| `POST` | `/api/transactions/reset` | Vraća početni skup od 10 transakcija |
| `DELETE` | `/api/transactions` | Briše sve transakcije |
| `POST` | `/api/process` | Stateless obrada prosleđene liste transakcija |

## Kategorije i CEP pravila

- **Podržane kategorije (svaka ima pravilo klasifikacije, knjiženja i `accumulate` agregacije):** `prihod`, `rashod`, `kredit`, `porez`, `donacija`, `pozajmica`, `povracaj`
- **CEP upozorenja (`TransactionStream`, `@expires(15d)`):**
  - `>= 3` velike transakcije (`> 100.000 RSD`) u poslednja 24h → `vise_velikih_transakcija_u_kratkom_periodu`, `sumnjiva_aktivnost`
  - `> 5` kupovina u poslednja 24h → `ucestalo_ponavljanje_transakcija`
  - `> 3` velike gotovinske transakcije u poslednja 24h → `povecan_broj_velikih_gotovinskih_transakcija`, `rizicno_ponasanje`
  - rast rashoda `> 30%` u poslednjih 7 dana u odnosu na period 7–14 dana unazad → `nagli_rast_rashoda`

## Dokumentacija

U folderu `dosc/` nalaze se specifikacija projekta (PDF) i dijagram klasa (`class_diagram.puml`, `class_diagram.png`).
