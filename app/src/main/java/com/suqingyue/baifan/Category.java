package com.suqingyue.baifan;

import java.util.ArrayList;
import java.util.List;

/** 消费分类定义。id 会写入数据库,不要随意改动。 */
public final class Category {

    public static final String BREAKFAST = "breakfast";
    public static final String LUNCH = "lunch";
    public static final String DINNER = "dinner";
    public static final String OTHER_FOOD = "other_food";
    public static final String OTHER = "other";

    /** 每条记录都带备注,备注由用户自由填写。 */
    public final String id;
    public final String label;

    public Category(String id, String label) {
        this.id = id;
        this.label = label;
    }

    private static List<Category> cache;

    /** 界面顺序:早、中、晚、其他食品、其他。 */
    public static List<Category> all() {
        if (cache == null) {
            List<Category> list = new ArrayList<>();
            list.add(new Category(BREAKFAST, "早饭"));
            list.add(new Category(LUNCH, "午饭"));
            list.add(new Category(DINNER, "晚饭"));
            list.add(new Category(OTHER_FOOD, "其他食品消费"));
            list.add(new Category(OTHER, "其他消费"));
            cache = list;
        }
        return cache;
    }

    public static String labelOf(String id) {
        for (Category c : all()) {
            if (c.id.equals(id)) {
                return c.label;
            }
        }
        return id;
    }
}
