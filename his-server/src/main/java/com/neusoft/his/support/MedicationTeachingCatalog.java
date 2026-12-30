package com.neusoft.his.support;

import java.util.Map;

/** A2固定教学规则/指导模板；仅覆盖演示目录4种药品，未知新药只由药师人工判断。 */
public final class MedicationTeachingCatalog {
    public static final String RULE_VERSION = "A2-TEACH-RX-20261229-v1";
    public static final String GUIDANCE_VERSION = "A2-GUIDE-20261229-v1";
    public static final String GENERAL_NOTE_ZH = "本指导由处方用法用量和教学模板生成，仅随已发药处方展示；不能替代药品说明书、药师当面指导或医生建议。如症状加重、过敏或出现明显不适，请及时联系医生或就医。";
    public static final String GENERAL_NOTE_EN = "This teaching guidance is generated from the prescribed usage and demo templates for dispensed medicines only. It does not replace the leaflet, pharmacist counselling or medical advice. If symptoms worsen or you have an allergic reaction or marked discomfort, contact a clinician promptly.";

    public record Ingredient(String nameZh, String nameEn) {}
    public record DrugNote(String noteZh, String noteEn) {}

    public static final Map<String, Ingredient> INGREDIENTS = Map.of(
            "D-AMOX", new Ingredient("阿莫西林", "Amoxicillin"),
            "D-IBU", new Ingredient("布洛芬", "Ibuprofen"),
            "D-GMQL", new Ingredient("感冒清热颗粒（复方）", "Ganmao Qingre granules (compound)"),
            "D-VC", new Ingredient("维生素C", "Vitamin C")
    );
    public static final Map<String, DrugNote> NOTES = Map.of(
            "D-AMOX", new DrugNote("请按医嘱完成疗程，不要自行增减或提前停药；如出现皮疹、面唇肿胀或呼吸困难，请立即停药并联系医生或就医。", "Follow the prescribed course; do not change or stop it on your own. If rash, facial/lip swelling or breathing difficulty occurs, stop and seek medical help promptly."),
            "D-IBU", new DrugNote("建议按说明书/医嘱饭后服用以减少胃部不适；不要与其他含同类止痛成分的药品重复服用。", "Take after food as instructed to reduce stomach upset; do not duplicate with other products containing the same pain-relief ingredient."),
            "D-GMQL", new DrugNote("请按医嘱或说明书服用；服药期间不要自行叠加成分不明的复方感冒药。", "Follow the prescription or leaflet; do not add other compound cold remedies with unclear ingredients."),
            "D-VC", new DrugNote("请按医嘱或说明书用量服用，避免长期自行大剂量补充。", "Use the prescribed or labelled amount; avoid long-term high-dose self-supplementation.")
    );

    private MedicationTeachingCatalog() {
    }
}
