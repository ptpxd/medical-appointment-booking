# Implementation Plan: Fejlesztői belépés és használati útmutató

**Branch**: nincs külön létrehozva | **Date**: 2026-12-11 | **Spec**: [spec.md](spec.md)

## Summary

Kizárólag `dev` profilban működő, szerepkörös Spring Security fejlesztői fiókok, meglévő adatokat megőrző inicializálással. A README bemutatja az indítást és valamennyi navigációs elemet.

## Technical Context

**Language/Version**: Java 21
**Primary Dependencies**: Spring Boot 3.4.5, Spring Security, Thymeleaf
**Storage**: PostgreSQL, meglévő `app_user`
**Testing**: JUnit, Spring Security Test és MockMvc
**Target Platform**: helyi fejlesztői környezet
**Project Type**: szerveroldali webalkalmazás
**Performance Goals**: nem változnak
**Constraints**: fejlesztői jelszavak csak a `dev` profilban; változatlan szerepkör-ellenőrzés
**Scale/Scope**: két helyi tesztazonosság, meglévő navigáció dokumentálása

## Constitution Check

- Olvashatóság és felelősség: külön `dev` konfiguráció, meglévő inicializáló javítása.
- Egyszerűség és következetesség: Spring Security és meglévő adattár használata; új függőség nélkül.
- Ellenőrizhetőség: profil, helyes és hibás belépés, szerepkörök, inicializálás és kijelentkezés tesztelése.
- Nem érintett viselkedés megőrzése: a szűrőlánc és a nem fejlesztői profil változatlan. Értékelés tervezés után: megfelel.

## Project Structure

### Documentation

`specs/003-development-login-guide/`: specifikáció, terv, kutatás, adatmodell, szerződés, gyorsellenőrzés és feladatok.

### Source Code

- `backend/src/main/java/hu/medicalappointment/booking/identity/`: biztonság és fejlesztői fiókok.
- `backend/src/test/java/hu/medicalappointment/booking/identity/`: célzott tesztek.
- `README.md`: indítás és navigációs útmutató.

**Structure Decision**: a meglévő Spring alkalmazáson belül maradunk; séma- vagy API-módosítás nem szükséges.

## Complexity Tracking

Nincs alkotmányos eltérés.
