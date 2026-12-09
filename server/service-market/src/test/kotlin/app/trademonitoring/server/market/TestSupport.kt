package app.trademonitoring.server.market

/**
 * Bus subscriptions in a running market module with one WebSocket client:
 * the candle publisher plus the client's trade and candle forwarders.
 * Tests wait for this count before publishing, or the message would be lost.
 */
const val BUS_SUBSCRIBERS_WITH_ONE_CLIENT = 3
