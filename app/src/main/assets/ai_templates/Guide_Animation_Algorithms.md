```markdown
# QFun 脚本 UI 动效与算法实现指南

【AI Agent 核心指令】
如果用户要求界面具备“弹性”、“跟随手势”、“呼吸感”、“流光”等高级动画效果，请提取本文件中的数学算法，并结合 Android 的 `ValueAnimator` 或自定义 `Runnable` 驱动渲染。

## 1. 核心数学与物理算法

### A. 阻尼弹簧算法 (Spring Dynamics)
用于：松手后的回弹、悬浮窗吸附边缘。
```java
// 在你的动画循环变量中持有以下状态
float velocity = 0;
// k (刚度): 0.1~0.3 (越大回弹越快)
// d (阻尼): 0.7~0.9 (越小摩擦力越大，晃动越少)
float applySpring(float currentPos, float targetPos, float k, float d) {
    float force = (targetPos - currentPos) * k;
    velocity = (velocity + force) * d;
    return currentPos + velocity;
}
```

### B. 线性平滑插值 (Lerp)
用于：平滑跟随手指、数值的柔和过渡。
```java
// factor 取 0.1f ~ 0.2f 最丝滑
float lerp(float current, float target, float factor) {
    return current + (target - current) * factor;
}
```

### C. 呼吸波形与极坐标 (Sine Wave & Polar)
用于：颜色呼吸渐变、环形菜单展开。
```java
// 呼吸浮动计算
float getBreathingValue(float speed, float range) {
    float t = System.currentTimeMillis() / 1000.0f;
    return (float)(Math.sin(t * speed) * range);
}

// 圆形展开菜单坐标计算
float[] getPolarPos(float centerX, float centerY, float angleDegree, float radius) {
    float x = centerX + radius * (float)Math.cos(Math.toRadians(angleDegree));
    float y = centerY + radius * (float)Math.sin(Math.toRadians(angleDegree));
    return new float