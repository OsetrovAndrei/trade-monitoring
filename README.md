# TradeMonitoring

Приложение с графиками криптовалют и токенизированных акций (позже акции США и, по желанию, MOEX) и лентой финансовых новостей. Нативный Android-клиент на Kotlin и Jetpack Compose, сервер на Kotlin и Ktor.

План и архитектура: [документ проекта](https://claude.ai/artifact/BGhs2BUYEQ9Dts6ccYw742).

## Структура

| Модуль | Что внутри |
| --- | --- |
| `core:model` | Общие модели без `android.*` и Ktor: `Symbol` (`БИРЖА:ТИКЕР`), таймфреймы, метки происхождения контента |
| `api-contract` | DTO REST и протокол WebSocket, общий для клиента и сервера |
| `server:platform` | `EventBus` (NATS или в памяти), конфиг из окружения, `/health`, JSON, логи |
| `server:service-market` | Биржи, свечи, аналитика, WebSocket-шлюз `/ws/v1/market` |
| `server:service-core-api` | Вход, рабочие пространства, портфель, правила алертов, история |
| `server:service-assistant` | ИИ-помощник на Claude |
| `server:service-workers` | Новости, проверка алертов, уведомления |
| `tools:architecture-tests` | Konsist-тесты границ: сервисы не импортируют друг друга, только платформа знает про NATS, общие модули без Android и Ktor |
| `app` | Android-приложение (minSdk 28, Android 9) |
| `build-logic` | Gradle convention-плагины `tm.kotlin-jvm` и `tm.ktor-service` |

## Запуск

```bash
# Сервер: сборка и тесты (без Android SDK)
./gradlew -Ptm.skipAndroid=true build

# Всё окружение: 4 сервиса, NATS JetStream, PostgreSQL + TimescaleDB, Redis
docker compose up --build
curl localhost:8081/health

# Android
./gradlew :app:installDebug
```

Без `NATS_URL` сервис запускается с шиной в памяти: удобно поднимать один сервис из IDE.

## Правила

1. Сервисы общаются только событиями через `EventBus` и HTTP-API из `api-contract`, не импортируя код друг друга.
2. У каждого сервиса своя схема в PostgreSQL (`market`, `core`, `assistant`, `workers`); чужие таблицы не читаем.
3. Всё, что связано с Россией, помечено `ContentOrigin.RU` и по умолчанию скрыто.
4. Секреты только через переменные окружения.
