package com.apex.core;

/**
 * One hand-designed task per level (2..100). A level cannot be reached until its task is done.
 * Table format: level|TYPE|target|Name[|custom description]
 */
public final class LevelTask {
    public enum Type {
        SPRINT_DISTANCE, KILL_NO_DAMAGE, MEDITATE, EXPLORE_BIOMES, MINE_DEEP, DODGE, CRAFT,
        SWIM_DISTANCE, SURVIVE_LOW_HP, PARKOUR, KILL_NO_ARMOR, ARROW_HITS, PARRY_CHAIN,
        NIGHT_SURVIVE, FISH, FALL_SURVIVE, ENCHANT, NETHER_TRAVEL, COMBO, REDSTONE,
        BOSS_KILL, BOSS_NO_ARMOR, RAID_WIN, FLOW_TRIAL, EGO_TRIAL
    }

    public final int level;
    public final Type type;
    public final int target;
    public final String name;
    public final String description;
    /** For boss tasks: registry id of the required boss, e.g. minecraft:wither. */
    public final String bossId;

    private LevelTask(int level, Type type, int target, String name, String description, String bossId) {
        this.level = level; this.type = type; this.target = target;
        this.name = name; this.description = description; this.bossId = bossId;
    }

    private static final String[] TABLE = {
        // --- 2-10: Пробуждение ---
        "2|SPRINT_DISTANCE|500|Разминка",
        "3|KILL_NO_DAMAGE|5|Первый урок",
        "4|MEDITATE|60|Тишина внутри",
        "5|EXPLORE_BIOMES|3|Взгляд вдаль",
        "6|MINE_DEEP|100|Под землёй",
        "7|DODGE|5|Шаг в сторону",
        "8|CRAFT|20|Руки мастера|Скрафти 20 железных предметов.",
        "9|SWIM_DISTANCE|300|Против течения",
        "10|SURVIVE_LOW_HP|30|На грани",
        // --- 11-20: Закалка тела ---
        "11|PARKOUR|10|Лёгкие ноги",
        "12|KILL_NO_ARMOR|10|Голая сила",
        "13|ARROW_HITS|10|Меткий глаз",
        "14|SPRINT_DISTANCE|2000|Второе дыхание",
        "15|PARRY_CHAIN|3|Первый отпор",
        "16|NIGHT_SURVIVE|1|Ночной дозор",
        "17|FISH|15|Терпение рыбака",
        "18|KILL_NO_DAMAGE|15|Чистая работа",
        "19|FALL_SURVIVE|25|Мягкая посадка",
        "20|BOSS_KILL|1|Страж глубин|Победи Древнего стража в подводном храме.|minecraft:elder_guardian",
        // --- 21-30: Острие ---
        "21|MEDITATE|180|Ровное дыхание",
        "22|EXPLORE_BIOMES|8|Широкий шаг",
        "23|DODGE|15|Тень удара",
        "24|MINE_DEEP|400|Жила глубин",
        "25|ENCHANT|10|Печать силы",
        "26|PARKOUR|25|Лёгкий как ветер",
        "27|SWIM_DISTANCE|1500|Глубокий вдох",
        "28|ARROW_HITS|20|Без промаха",
        "29|KILL_NO_ARMOR|25|Кожа как броня",
        "30|RAID_WIN|1|Защитник деревни|Отбей один набег на деревню.",
        // --- 31-40: Закалка духа ---
        "31|NETHER_TRAVEL|1000|Путь через пекло",
        "32|SURVIVE_LOW_HP|90|Хрупкая нить",
        "33|PARRY_CHAIN|6|Стена из щита",
        "34|COMBO|15|Непрерывный натиск",
        "35|SPRINT_DISTANCE|8000|Бег без финиша",
        "36|FISH|40|Мастер удочки",
        "37|MEDITATE|300|Спокойная гладь",
        "38|DODGE|30|Призрачный шаг",
        "39|REDSTONE|30|Инженер",
        "40|MINE_DEEP|1500|Хозяин шахт",
        // --- 41-50: Дорога к Потоку ---
        "41|EXPLORE_BIOMES|15|Картограф",
        "42|KILL_NO_DAMAGE|30|Неприкасаемый",
        "43|FALL_SURVIVE|60|Шаг в бездну",
        "44|ENCHANT|25|Кузнец чар",
        "45|BOSS_KILL|1|Тёмный череп|Победи Иссушителя.|minecraft:wither",
        "46|PARKOUR|50|Лёгкое касание",
        "47|PARRY_CHAIN|10|Зеркало клинка",
        "48|NIGHT_SURVIVE|3|Три ночи без сна",
        "49|SURVIVE_LOW_HP|180|Последнее сердце",
        "50|FLOW_TRIAL|1|Испытание Потока|Пройди 300 блоков в полной темноте (свет 0-2, без факелов рядом) и убей 5 мобов, стоя в темноте.",
        // --- 51-65: Сила Потока ---
        "51|SPRINT_DISTANCE|20000|Ветер за спиной",
        "52|KILL_NO_ARMOR|50|Тело как сталь",
        "53|ARROW_HITS|35|Глаз охотника",
        "54|DODGE|60|Неуловимый",
        "55|MEDITATE|600|Глубокая тишина",
        "56|SWIM_DISTANCE|5000|Морской путь",
        "57|NETHER_TRAVEL|4000|Хозяин Незера",
        "58|COMBO|30|Бесконечный ритм",
        "59|ENCHANT|60|Мастер рун",
        "60|BOSS_KILL|1|Конец Края|Победи Дракона Края.|minecraft:ender_dragon",
        "61|PARRY_CHAIN|15|Железная воля щита",
        "62|KILL_NO_DAMAGE|50|Призрак поля боя",
        "63|FISH|100|Дары глубин",
        "64|MINE_DEEP|5000|Сердце земли",
        "65|REDSTONE|80|Архитектор механизмов",
        // --- 66-80: Экстремум ---
        "66|PARKOUR|100|Танец на высоте",
        "67|NIGHT_SURVIVE|7|Неделя без сна",
        "68|SURVIVE_LOW_HP|300|Танец со смертью",
        "69|EXPLORE_BIOMES|30|Путешественник мира",
        "70|RAID_WIN|3|Щит королевства|Отбей три набега на деревню.",
        "71|FALL_SURVIVE|100|Прыжок веры",
        "72|DODGE|100|Тень без формы",
        "73|KILL_NO_ARMOR|100|Живой клинок",
        "74|ARROW_HITS|60|Стрела судьбы",
        "75|BOSS_KILL|3|Три стража|Победи трёх Древних стражей.|minecraft:elder_guardian",
        "76|COMBO|50|Шквал ударов",
        "77|PARRY_CHAIN|25|Непробиваемый",
        "78|SPRINT_DISTANCE|50000|Бег до горизонта",
        "79|MEDITATE|1200|Покой бури",
        "80|BOSS_NO_ARMOR|1|Голый вызов|Победи Иссушителя без брони на себе.|minecraft:wither",
        // --- 81-99: Легенда ---
        "81|SURVIVE_LOW_HP|600|Тонкая грань",
        "82|KILL_NO_DAMAGE|100|Безупречный",
        "83|ENCHANT|120|Хранитель чар",
        "84|NETHER_TRAVEL|10000|Повелитель Незера",
        "85|SWIM_DISTANCE|15000|Океанский путь",
        "86|PARKOUR|200|Вечный прыжок",
        "87|NIGHT_SURVIVE|14|Две недели ночей",
        "88|PARRY_CHAIN|40|Бастион",
        "89|DODGE|200|Эхо шага",
        "90|BOSS_NO_ARMOR|1|Дракон без брони|Победи Дракона Края без брони на себе.|minecraft:ender_dragon",
        "91|MINE_DEEP|20000|Ядро мира",
        "92|COMBO|100|Вихрь клинков",
        "93|FISH|300|Хозяин вод",
        "94|REDSTONE|200|Мастер схем",
        "95|KILL_NO_ARMOR|250|Тело-оружие",
        "96|ARROW_HITS|100|Бессмертный лучник",
        "97|MEDITATE|3600|Час тишины",
        "98|SURVIVE_LOW_HP|1200|Дыхание у края",
        "99|PARRY_CHAIN|60|Последняя стена",
        // --- 100: Эго ---
        "100|EGO_TRIAL|1|Испытание Эго|Команда /apex ego призывает Тень: двойника с твоими уровнями и снаряжением. Победи его без лечения. Умрёшь или исцелишься, и Тень исчезнет; повтор через 5 минут.",
    };

    private static final LevelTask[] TASKS = new LevelTask[XpCurve.MAX_ATTRIBUTE_LEVEL + 1];

    static {
        for (String row : TABLE) {
            String[] p = row.split("\\|");
            int level = Integer.parseInt(p[0]);
            Type type = Type.valueOf(p[1]);
            int target = Integer.parseInt(p[2]);
            String desc = (p.length > 4 && p[4].length() > 0) ? p[4] : template(type, target);
            String boss = p.length > 5 ? p[5] : null;
            TASKS[level] = new LevelTask(level, type, target, p[3], desc, boss);
        }
    }

    private static String template(Type t, int n) {
        switch (t) {
            case SPRINT_DISTANCE: return "Пробеги " + n + " блоков спринтом.";
            case KILL_NO_DAMAGE:  return "Убей " + n + " враждебных мобов подряд, не получив ни одного удара.";
            case MEDITATE:        return "Медитируй суммарно " + n + " секунд (Shift на месте), когда рядом нет мобов.";
            case EXPLORE_BIOMES:  return "Посети " + n + " разных биомов.";
            case MINE_DEEP:       return "Добудь " + n + " блоков ниже Y=40.";
            case DODGE:           return "Уклонись рывком (клавиша V) от " + n + " атак: рывок за мгновение до удара.";
            case SWIM_DISTANCE:   return "Проплыви " + n + " блоков.";
            case SURVIVE_LOW_HP:  return "Продержись " + n + " секунд на 3 сердцах или меньше. Любое лечение сбрасывает счётчик.";
            case PARKOUR:         return "Сделай " + n + " прыжков через разрыв (от 2 блоков) подряд, не стоя на месте дольше секунды.";
            case KILL_NO_ARMOR:   return "Убей " + n + " мобов без брони на себе.";
            case ARROW_HITS:      return "Попади из лука " + n + " раз подряд.";
            case PARRY_CHAIN:     return "Идеально парируй щитом " + n + " атак подряд: поднимай щит прямо перед ударом.";
            case NIGHT_SURVIVE:   return "Проведи " + n + " ночей под открытым небом, не ложась спать.";
            case FISH:            return "Выловь " + n + " предметов удочкой.";
            case FALL_SURVIVE:    return "Приземлись без урона с высоты " + n + "+ блоков, смягчив падение.";
            case ENCHANT:         return "Зачаруй " + n + " предметов.";
            case NETHER_TRAVEL:   return "Пройди " + n + " блоков по Незеру пешком.";
            case COMBO:           return "Нанеси " + n + " ударов подряд по одному врагу (пауза не дольше 1,5 с) и не получи урона.";
            case REDSTONE:        return "Установи " + n + " редстоун-деталей.";
            default:              return t.name() + " x" + n;
        }
    }

    public static LevelTask forLevel(int level) {
        if (level < 2 || level > XpCurve.MAX_ATTRIBUTE_LEVEL)
            throw new IllegalArgumentException("level must be 2..100");
        return TASKS[level];
    }
}
