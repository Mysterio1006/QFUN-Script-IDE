```markdown
# QFun 脚本 UI 防崩与构建规范

【AI Agent 核心指令】
脚本如果需要创建图形界面（设置面板、悬浮窗等），请严格遵守以下规则。

## 1. 绝对禁忌
- 【禁止】绝对禁止使用 XML 布局文件！所有 View 必须用纯 Java 代码动态实例化（如 `new LinearLayout(act)`）。
- 【禁止】禁止在 IO 线程操作 UI，必须包裹在 `getNowActivity().runOnUiThread(() -> { ... });` 中。
- 【禁止】不要全屏 Dialog，宽度必须限制在屏幕的 85%。

## 2. 标准卡片弹窗构建模板 (直接使用)
当用户要求“写一个设置界面”、“提供可视化面板”时，请完整套用以下代码骨架：

```java
import android.app.Dialog;
import android.app.Activity;
import android.widget.*;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Color;

void showSettingsPanel() {
    Activity act = getNowActivity();
    if (act == null) return;

    act.runOnUiThread(() -> {
        try {
            Dialog dialog = new Dialog(act);
            dialog.requestWindowFeature(1); // 去除标题栏
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(0)); // 必须设为全透明

            // 外层容器与间距
            FrameLayout outer = new FrameLayout(act);
            int margin = (int)(24 * act.getResources().getDisplayMetrics().density);
            outer.setPadding(margin, margin, margin, margin);

            // 滚动层
            ScrollView scroll = new ScrollView(act);
            outer.addView(scroll);

            // 核心卡片容器 (白底大圆角)
            LinearLayout card = new LinearLayout(act);
            card.setOrientation(LinearLayout.VERTICAL);
            GradientDrawable cardBg = new GradientDrawable();
            cardBg.setColor(Color.WHITE);
            cardBg.setCornerRadius(16 * act.getResources().getDisplayMetrics().density);
            card.setBackground(cardBg);
            card.setPadding(margin, margin, margin, margin);
            scroll.addView(card);

            // --- 在此处动态 addView 你的业务控件 (TextView, EditText, Switch 等) ---
            TextView title = new TextView(act);
            title.setText("脚本设置");
            title.setTextSize(18);
            title.setTextColor(Color.parseColor("#222222"));
            card.addView(title);
            // -------------------------------------------------------------

            dialog.setContentView(outer);
            int width = (int)(act.getResources().getDisplayMetrics().widthPixels * 0.85);
            dialog.getWindow().setLayout(width, -2);
            dialog.show();
        } catch (Exception e) {
            log("ui_error.log", "UI 渲染失败: " + e.getMessage());
        }
    });
}
```

## 3. UI 色彩标准 (必须使用 Color.parseColor)
- **主色调 (按钮/强调)**：`Color.parseColor("#3B71FE")`
- **输入框底色**：`Color.parseColor("#F7F8FA")`
- **主标题文字**：`Color.parseColor("#222222")`
- **次级文字 (提示/未选中)**：`Color.parseColor("#999999")`
- **圆角生成辅助法**：
```java
GradientDrawable makeBg(String hexColor, float radiusDp, Activity act) {
    GradientDrawable d = new GradientDrawable();
    d.setColor(Color.parseColor(hexColor));
    d.setCornerRadius(radiusDp * act.getResources().getDisplayMetrics().density);
    return d;
}
```
```

---