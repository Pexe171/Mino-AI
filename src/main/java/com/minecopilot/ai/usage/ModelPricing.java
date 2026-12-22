package com.minecopilot.ai.usage;

import java.util.Map;

/**
 * Precos por modelo em USD por milhao de tokens.
 *
 * <p>Tabela editavel pelo usuario em {@code minecopilot-pricing.json}; modelos
 * desconhecidos custam zero e sao marcados como "preco desconhecido" no
 * relatorio, nunca inventados.</p>
 */
public final class ModelPricing {
    public record Price(double inputPerMillion, double outputPerMillion) {
        public static final Price FREE = new Price(0, 0);

        public double cost(int inputTokens, int outputTokens) {
            return inputTokens / 1_000_000.0 * inputPerMillion
                    + outputTokens / 1_000_000.0 * outputPerMillion;
        }
    }

    private final Map<String, Price> prices;

    public ModelPricing(Map<String, Price> prices) {
        this.prices = Map.copyOf(prices);
    }

    /** Casa pelo nome exato ou pelo prefixo mais longo conhecido. */
    public Price priceFor(String model) {
        if (model == null || model.isBlank()) return Price.FREE;
        Price exact = prices.get(model);
        if (exact != null) return exact;
        String best = null;
        for (String key : prices.keySet()) {
            if (model.startsWith(key) && (best == null || key.length() > best.length())) {
                best = key;
            }
        }
        return best == null ? Price.FREE : prices.get(best);
    }

    public boolean isKnown(String model) {
        return prices.containsKey(model) || priceFor(model) != Price.FREE;
    }
}
