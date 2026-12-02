# Backend

| Dossier | Rôle | Port |
|---|---|---|
| `gateway/` | API Gateway (celle de l'équipe, déjà utilisée par Examen) avec les routes Examen **et** Payment | 8089 |
| `payment-service/` | Microservice Gestion des paiements | 8084 |

Les deux s'enregistrent dans le même serveur Eureka (`http://localhost:8761`).

Démarrage : Eureka, puis `gateway`, puis `payment-service` (voir `payment-service/README.md`).
```powershell
cd gateway ; .\mvnw.cmd spring-boot:run
cd ..\payment-service ; $env:DB_PASSWORD="..." ; mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```
Si votre dépôt contient déjà le dossier `Gateway` de l'équipe, copiez uniquement
`gateway/src/main/resources/application.properties` dedans (les routes Examen y sont conservées).
