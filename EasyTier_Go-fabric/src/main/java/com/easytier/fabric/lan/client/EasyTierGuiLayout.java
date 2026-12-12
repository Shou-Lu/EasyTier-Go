package com.easytier.fabric.lan.client;

import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.ParentElement;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.LayoutWidget;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * 界面注入的“软绑定”布局工具。
 *
 * 旧实现通过比较按钮的**显示文本**（如“保存并退回”/“Save and Quit”）来定位锚点，
 * 一旦语言变化、多人游戏里按钮变成“断开连接”、或整合包替换了按钮文本，就会失配，
 * 导致 EasyTier 按钮退回固定坐标并与原版按钮重叠。
 *
 * 这里改为两级软绑定：
 * 1) 优先按**翻译键**定位（TranslatableTextContent 的 key），与语言完全无关；
 * 2) 找不到时按**几何结构**兜底（同一行/最靠下的全宽按钮等）。
 *
 * 定位到锚点后再用“候选行 + 重叠检测”挑一个真正空着的行，绝不覆盖已有按钮。
 */
public final class EasyTierGuiLayout {

    /** 注入按钮的标准高度 */
    public static final int BUTTON_H = 20;
    /** 行间距 */
    public static final int ROW_GAP = 4;
    /** 控件图遍历深度上限（防御异常容器） */
    private static final int MAX_DEPTH = 32;

    /** 距离屏幕边缘的最小留白 */
    public static final int EDGE = 4;
    /** findFreeRow 表示整屏没有任何可用空行 */
    public static final int NO_ROW = Integer.MIN_VALUE;
    /** 角落紧凑按钮尺寸 */
    public static final int COMPACT = 20;

    private EasyTierGuiLayout() {
    }

    /**
     * 递归收集界面里所有可点击控件（兼容 GridWidget / 各种容器包装）。
     */
    public static List<ClickableWidget> collectWidgets(Screen screen) {
        List<ClickableWidget> out = new ArrayList<>();
        if (screen == null) {
            return out;
        }
        // 防御：用身份集 + 深度上限防止任何异常控件图导致无限递归 / StackOverflowError
        Set<Object> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Element child : screen.children()) {
            collectInto(child, out, visited, 0);
        }
        return out;
    }

    private static void collectInto(Object element, List<ClickableWidget> out,
                                    Set<Object> visited, int depth) {
        if (element == null || depth > MAX_DEPTH || !visited.add(element)) {
            return;
        }
        if (element instanceof ClickableWidget widget) {
            if (!out.contains(widget)) {
                out.add(widget);
            }
        }
        if (element instanceof LayoutWidget layout) {
            layout.forEachElement(child -> collectInto(child, out, visited, depth + 1));
        } else if (element instanceof ParentElement parent) {
            for (Element child : parent.children()) {
                collectInto(child, out, visited, depth + 1);
            }
        }
    }

    /**
     * 取文本的翻译键；硬编码文本返回空串。
     */
    public static String translationKey(Text text) {
        if (text != null && text.getContent() instanceof TranslatableTextContent content) {
            return content.getKey();
        }
        return "";
    }

    /**
     * 按翻译键查找控件（多个键任意匹配，后面优先）。
     */
    public static ClickableWidget findByKeys(List<ClickableWidget> widgets, String... keys) {
        // 按键的优先级匹配：keys[0] 最优先；同一键命中多个时取最靠下的那个
        for (String wanted : keys) {
            ClickableWidget best = null;
            for (ClickableWidget widget : widgets) {
                if (!wanted.equals(translationKey(widget.getMessage()))) {
                    continue;
                }
                if (best == null || widget.getY() > best.getY()) {
                    best = widget;
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    /**
     * 几何兜底：最靠下的一个满足条件的控件（通常是底部主按钮行）。
     */
    public static ClickableWidget bottomMost(List<ClickableWidget> widgets, Predicate<ClickableWidget> filter) {
        ClickableWidget best = null;
        for (ClickableWidget widget : widgets) {
            if (!filter.test(widget)) {
                continue;
            }
            if (best == null || widget.getY() > best.getY()
                    || (widget.getY() == best.getY() && widget.getX() < best.getX())) {
                best = widget;
            }
        }
        return best;
    }

    /**
     * 在屏幕内挑一个不与任何已有控件重叠的行。
     *
     * @param preferredTop 期望的 y（通常是锚点下方）
     * @param alignLeft    期望的左边界
     * @param width        按钮宽度
     * @param screenHeight 屏幕高度
     * @param avoid        需要避让的控件（一般传 null 表示避让全部）
     */
    public static int findFreeRow(List<ClickableWidget> widgets, int preferredTop, int alignLeft,
                                  int width, int screenHeight, List<ClickableWidget> avoid) {
        List<ClickableWidget> occupied = avoid != null ? avoid : widgets;
        int minTop = EDGE;
        int maxTop = screenHeight - BUTTON_H - EDGE;
        if (maxTop < minTop) {
            maxTop = minTop;
        }
        int step = BUTTON_H + ROW_GAP;

        // 以期望位置为起点，向下再向上扫描；候选位置不提前 clamp，保证每个候选都不同
        for (int i = 0; i <= 12; i++) {
            int down = preferredTop + i * step;
            if (down <= maxTop && !overlapsAny(occupied, alignLeft, down, width, BUTTON_H)) {
                return down;
            }
            if (i == 0) {
                continue;
            }
            int up = preferredTop - i * step;
            if (up >= minTop && !overlapsAny(occupied, alignLeft, up, width, BUTTON_H)) {
                return up;
            }
        }
        // 局部扫描没找到空行时，整屏从下往上再找一次（原版按钮行之间通常没有空隙，
        // 但屏幕底部/顶部一般都有富余空间）
        for (int candidate = maxTop; candidate >= minTop; candidate -= step) {
            if (!overlapsAny(occupied, alignLeft, candidate, width, BUTTON_H)) {
                return candidate;
            }
        }
        for (int candidate = maxTop; candidate >= minTop; candidate--) {
            if (!overlapsAny(occupied, alignLeft, candidate, width, BUTTON_H)) {
                return candidate;
            }
        }
        // 整屏都被占满：返回 NO_ROW，由调用方改用角落紧凑按钮
        return NO_ROW;
    }

    public static int clampTop(int top, int screenHeight) {
        int max = screenHeight - BUTTON_H - EDGE;
        if (max < EDGE) {
            return EDGE;
        }
        return Math.max(EDGE, Math.min(top, max));
    }

    /**
     * 矩形是否与任一控件重叠（带 2 像素容差，避免视觉上贴在一起）。
     */
    public static boolean overlapsAny(List<ClickableWidget> widgets, int x, int y, int w, int h) {
        for (ClickableWidget widget : widgets) {
            if (!widget.visible) {
                continue;
            }
            if (widget.getX() < x + w + 2 && x < widget.getX() + widget.getWidth() + 2
                    && widget.getY() < y + h + 2 && y < widget.getY() + widget.getHeight() + 2) {
                return true;
            }
        }
        return false;
    }

    /**
     * 锚点下方一行的期望 y。
     */
    public static int below(ClickableWidget anchor) {
        return anchor == null ? -1 : anchor.getY() + anchor.getHeight() + ROW_GAP;
    }

    /**
     * 锚点上方一行的期望 y。
     */
    public static int above(ClickableWidget anchor) {
        return anchor == null ? -1 : anchor.getY() - BUTTON_H - ROW_GAP;
    }

    /**
     * 角落紧凑按钮位置（用于整屏被原版/整合包按钮占满、放不下整行按钮的情况）。
     * 依次尝试右下、右上、左下、左上；都占用时返回 null。
     *
     * @return {x, y} 或 null
     */
    public static int[] findCompactCorner(List<ClickableWidget> widgets, int screenWidth, int screenHeight) {
        int right = screenWidth - COMPACT - EDGE;
        int left = EDGE;
        int bottom = screenHeight - COMPACT - EDGE;
        int top = EDGE;
        int[][] candidates = {{right, bottom}, {right, top}, {left, bottom}, {left, top}};
        for (int[] spot : candidates) {
            if (!overlapsAny(widgets, spot[0], spot[1], COMPACT, COMPACT)) {
                return spot;
            }
        }
        return null;
    }
}
