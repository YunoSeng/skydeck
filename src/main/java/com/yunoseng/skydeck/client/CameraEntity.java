package com.yunoseng.skydeck.client;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

/**
 * 云台相机实体：一个不加入世界、不渲染、无碰撞的“视角锚点”。
 *
 * <p>它被临时塞进 <code>Minecraft.renderViewEntity</code>，让原版渲染管线把镜头架到
 * 它的位置上。之所以必须继承 {@link EntityLivingBase}，是因为
 * <code>EntityRenderer.orientCamera()</code> 会把 renderViewEntity 直接强转成
 * EntityLivingBase。</p>
 *
 * <p>注意三点：</p>
 * <ul>
 *   <li><code>yOffset</code> 必须设成 1.62，orientCamera 用
 *       <code>yOffset - 1.62F</code> 作为眼高偏移，设为其它值镜头会整体上下漂。</li>
 *   <li><code>getEyeHeight()</code> 必须返回 0.12（和 EntityPlayer 一样），见下面
 *       {@link #getEyeHeight()} 的注释——否则装 Neodymium 时整片地形会上下错位。</li>
 *   <li>这里的 y 坐标就是镜头所在高度（不含眼高），云台位置由
 *       {@link OverviewCamera} 逐帧算好写进来。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public class CameraEntity extends EntityLivingBase {

    private static final ItemStack[] NO_ITEMS = new ItemStack[0];

    public CameraEntity(World world) {
        super(world);
        this.setSize(0.6F, 1.8F);
        this.yOffset = 1.62F;
    }

    /**
     * 眼高必须和玩家一致。
     *
     * <p>原版 {@code EntityRenderer.orientCamera()} 用的是 {@code yOffset}（1.62），
     * 跟这个方法无关，所以这里改成多少都不影响原版镜头。</p>
     *
     * <p>但 Neodymium（makamys 的 1.7.10 渲染优化模组）在
     * {@code NeoRenderer.preRenderSortedRenderers()} 里是这么算镜头原点的：</p>
     *
     * <pre>eyePosY = rve.posY + rve.getEyeHeight();</pre>
     *
     * <p>{@code EntityLivingBase.getEyeHeight()} 默认是 {@code height * 0.85F}，
     * 我们这具 1.8 高的相机实体会返回 1.53，于是 Neodymium 认为镜头比实际高了
     * 1.53 格，地形、区块网格整体错位（方块和实体之间“差一格多”）。玩家实体
     * 之所以没事，是因为 {@code EntityPlayer} 把 getEyeHeight() 覆写成了 0.12。
     * 这里跟着返回 0.12，就和原版玩家完全对齐。</p>
     */
    @Override
    public float getEyeHeight() {
        return 0.12F;
    }

    @Override
    public ItemStack getHeldItem() {
        return null;
    }

    @Override
    public ItemStack getEquipmentInSlot(int slot) {
        return null;
    }

    @Override
    public void setCurrentItemOrArmor(int slot, ItemStack stack) {
        // 相机不穿装备
    }

    @Override
    public ItemStack[] getLastActiveItems() {
        return NO_ITEMS;
    }
}
