package sopvn.demo.game.dto;

import java.util.LinkedHashMap;
import java.util.Map;

public record GameRuleOddsConfig(
        Long bindingId,
        Long ruleSetId,
        Integer ruleSetVersion,
        String ruleConfigJson,
        Long oddsProfileId,
        String oddsProfileCode,
        String oddsProfileName,
        String oddsParamsJson
) {
    public Map<String, Object> toPayload(Map<String, Object> parsedRuleConfig, Map<String, Object> parsedOddsParams) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("bindingId", bindingId);

        Map<String, Object> ruleset = new LinkedHashMap<>();
        ruleset.put("id", ruleSetId);
        ruleset.put("version", ruleSetVersion);
        ruleset.put("config", parsedRuleConfig == null ? Map.of() : parsedRuleConfig);
        ruleset.put("configJson", ruleConfigJson == null ? "{}" : ruleConfigJson);
        out.put("ruleset", ruleset);

        Map<String, Object> oddsProfile = new LinkedHashMap<>();
        oddsProfile.put("id", oddsProfileId);
        oddsProfile.put("code", oddsProfileCode);
        oddsProfile.put("name", oddsProfileName);
        oddsProfile.put("params", parsedOddsParams == null ? Map.of() : parsedOddsParams);
        oddsProfile.put("paramsJson", oddsParamsJson == null ? "{}" : oddsParamsJson);
        out.put("oddsProfile", oddsProfile);
        out.put("odds", parsedOddsParams == null ? Map.of() : parsedOddsParams);
        return out;
    }
}
