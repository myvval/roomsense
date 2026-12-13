# RoomSense

Automatizovaný rezervační a přístupový systém pro učebny, který propojuje dveřní hardware (RFID čtečku a dotykový displej) se Spring Boot backendem a databází PostgreSQL.

## Hlavní funkce
- **Správa rezervací a denní rozvrh:** Přehled 13 hodinových slotů (07:00–20:00, `Europe/Prague`) s databázovou ochranou proti kolizím (`no_overlap`).
- **RFID Check-in / Check-out:** Přiložení karty potvrdí příchod (`CONFIRMED` → `ACTIVE`), opětovné přiložení ukončí rezervaci (`ACTIVE` → `COMPLETED`).
- **Ad-hoc rezervace:** Přiložením karty u volné učebny se okamžitě vytvoří aktivní rezervace.
- **Automatický životní cyklus (plánováno):** Uvolnění neobsazených rezervací (`GHOST`) a detekce přetažení (`OVERSTAY`).

## Použité technologie
- **Backend:** Java 21, Spring Boot 4, Spring Data JPA, Flyway
- **Databáze:** PostgreSQL 17 (`btree_gist`)
- **Frontend (Kiosk UI):** HTML5, CSS, Vanilla JS (servírované přímo ze Spring Bootu)
- **Hardware / IoT:** Arduino Uno, RFID RC522, Raspberry Pi 4 + 5" dotykový displej, Python (`serial_bridge.py`)
- **Nasazení:** Docker & Docker Compose *(rozpracováno)*

## Struktura projektu
- `backend/` – Spring Boot aplikace, REST API, Flyway migrace a statický frontend
- `arduino/` – firmware pro Arduino Uno a čtečku RC522 *(rozpracováno)*
- `raspberry/` – sériový můstek (`serial_bridge.py`) a konfigurace kiosku *(rozpracováno)*

## Spuštění
> **TODO:** Návod na spuštění (Docker Compose a lokální prostředí) bude doplněn, až bude hotová kontejnerizace.

## Hlavní API endpointy
| Metoda | Endpoint | Popis |
| --- | --- | --- |
| `GET` / `POST` | `/api/rooms` | Výpis a vytvoření učebny |
| `GET` | `/api/rooms/{id}/schedule?date=YYYY-MM-DD` | Denní rozvrh učebny |
| `POST` | `/api/rooms/{id}/scan` | Zpracování RFID skenu (`{"cardUid": "..."}`) |
| `GET` / `POST` | `/api/reservations` | Výpis a vytvoření rezervace |
| `GET` / `POST` | `/api/users` | Výpis a vytvoření uživatele |
