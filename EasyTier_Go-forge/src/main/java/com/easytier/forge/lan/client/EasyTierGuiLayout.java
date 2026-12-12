package com.easytier.forge.lan.client;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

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
 * 1) 优先按**翻译键**定位（TranslatableContents.key），与语言完全无关；
 * 2) 找不到时按**几何结构**兜底（同一行/最靠下的按钮等）。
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
     * 递归收集界面里所有可点击控件（兼容各种容器/布局包装）。
     */
    public static List<AbstractWidget> collectWidgets(Screen screen) {
        List<AbstractWidget> out = new ArrayList<>();
        if (screen == null) {
            return out;
        }
        // 防御：用身份集 + 深度上限防止任何异常控件图导致无限递归 / StackOverflowError
        Set<Object> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        for (GuiEventListener child : screen.children()) {
            collectInto(child, out, visited, 0);
        }
        return out;
    }

    private static void collectInto(Object element, List<AbstractWidget> out,
                                    Set<Object> visited, int depth) {
        if (element == null || depth > MAX_DEPTH || !visited.add(element)) {
            return;
        }
        if (element instanceof AbstractWidget widget) {
            if (!out.contains(widget)) {
                out.add(widget);
            }
        }
        if (element instanceof LayoutElement layout) {
            layout.visitWidgets(child -> {
                if (!out.contains(child)) {
                    out.add(child);
                }
            });
        } else if (element instanceof ContainerEventHandler container) {
            for (GuiEventListener child : container.children()) {
                collectInto(child, out, visited, depth + 1);
            }
        }
    }

    /**
     * 取文本的翻译键；硬编码文本返回空串。
     */
    public static String translationKey(Component text) {
        if (text != null && text.getContents() instanceof TranslatableContents contents) {
            return contents.getKey();
        }
        return "";
    }

    /**
     * 按翻译键查找控件（多个键任意匹配，后面优先）。
     */
    public static AbstractWidget findByKeys(List<AbstractWidget> widgets, String... keys) {
        // 按键的优先级匹配：keys[0] 最优先；同一键命中多个时取最靠下的那个
        for (String wanted : keys) {
            AbstractWidget best = null;
            for (AbstractWidget widget : widgets) {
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
    public static AbstractWidget bottomMost(List<AbstractWidget> widgets,
                                            Predicate<AbstractWidget> filter) {
        AbstractWidget best = null;
        for (AbstractWidget widget : widgets) {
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
     */
    public static int findFreeRow(List<AbstractWidget> widgets, int preferredTop, int alignLeft,
                                  int width, int screenHeight, List<AbstractWidget> avoid) {
        List<AbstractWidget> occupied = avoid != null ? avoid : widgets;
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
        // 局部扫描没找到空行时，整屏从下往上再找一次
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
     * 矩形是否与任一控件重叠（带 2 像素容差）。
     */
    public static boolean overlapsAny(List<AbstractWidget> widgets, int x, int y, int w, int h) {
        for (AbstractWidget widget : widgets) {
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

    public static int below(AbstractWidget anchor) {
        return anchor == null ? -1 : anchor.getY() + anchor.getHeight() + ROW_GAP;
    }

    public static int above(AbstractWidget anchor) {
        return anchor == null ? -1 : anchor.getY() - BUTTON_H - ROW_GAP;
    }

    /**
     * 角落紧凑按钮位置（用于整屏被原版/整合包按钮占满、放不下整行按钮的情况）。
     * 依次尝试右下、右上、左下、左上；都占用时返回 null。
     */
    public static int[] findCompactCorner(List<AbstractWidget> widgets, int screenWidth, int screenHeight) {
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
