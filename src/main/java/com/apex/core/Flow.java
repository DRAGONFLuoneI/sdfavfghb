package com.apex.core;

/** The five Flows unlocked at level 50. */
public enum Flow {
    TIDE("Поток Прилива", "Чем дольше бежишь без остановки, тем быстрее становишься."),
    SILENCE("Поток Тишины", "Враги вокруг замедляются и подсвечиваются."),
    RESONANCE("Поток Резонанса", "Удар после идеального парирования бьёт цепью по врагам рядом."),
    FORGE("Поток Горна", "Ускоряет добычу и крафт, даёт ночное зрение."),
    ECHO("Поток Эха", "Каждый твой удар повторяется эхом через мгновение.");

    public final String title;
    public final String text;

    Flow(String title, String text) { this.title = title; this.text = text; }

    public static Flow byIndex(int i) {
        Flow[] v = values();
        return v[((i % v.length) + v.length) % v.length];
    }
}
