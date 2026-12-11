package studio.osx2.necrocraft.client;

import java.io.IOException;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import studio.osx2.necrocraft.GoblinShopMenu;

public final class GoblinShopScreen extends GuiContainer {
    private static final String KEY="goblin.shop.";
    private static final int PAPER=0xffe6cb99, INK=0xff392820, GOLD=0xffb98a4f, SAND=0xfff5dcad;
    private static final int SLATE=0xff2e3534, LIGHT=0xffaeb9a3, PAGE_SIZE=4;
    private static final String[] TABS={"buy_tab","sell_tab","smelt_tab","decor_tab","order_tab"};
    private static final int TAB_STEP=53, TAB_WIDTH=51;
    private final GoblinShopMenu menu;
    private int tab, page, selected;

    public GoblinShopScreen(GoblinShopMenu menu) {
        super(menu);this.menu=menu;xSize=278;ySize=231;
    }

    private int pages(){return (GoblinShopMenu.tabSize(tab)+PAGE_SIZE-1)/PAGE_SIZE;}
    private int rows(){return Math.min(PAGE_SIZE,GoblinShopMenu.tabSize(tab)-page*PAGE_SIZE);}
    private int id(int row){return GoblinShopMenu.offerId(tab,page*PAGE_SIZE+row);}
    private boolean smelting(){return tab==GoblinShopMenu.SMELT_TAB;}
    private boolean orders(){return tab==GoblinShopMenu.ORDER_TAB;}
    private boolean decor(){return tab==GoblinShopMenu.DECOR_TAB;}
    private boolean purchaseTab(){return tab==GoblinShopMenu.BUY_TAB||decor();}
    private void select(int value){if(selected!=value){selected=value;menu.clearFeedback();}}

    @Override public void drawScreen(int mouseX,int mouseY,float partial){
        drawDefaultBackground();
        super.drawScreen(mouseX,mouseY,partial);
        renderHoveredToolTip(mouseX,mouseY);
        if(over(mouseX,mouseY,248,6,16,16))renderToolTip(GoblinShopMenu.currency(1),mouseX,mouseY);
        GoblinShopMenu.Offer offer=menu.offer(selected);
        if(orders()&&offer!=null){
            if(over(mouseX,mouseY,205,76,16,16))renderToolTip(offer.cost,mouseX,mouseY);
            if(over(mouseX,mouseY,235,76,16,16))renderToolTip(offer.extra,mouseX,mouseY);
        }
        if(offer!=null)for(int i=0;i<offer.goods.length;i++)
            if(over(mouseX,mouseY,147+i*21,75,16,16))renderToolTip(offer.goods[i],mouseX,mouseY);
    }

    @Override protected void drawGuiContainerBackgroundLayer(float partial,int x,int y){
        panel(0,0,278,231,0xff161a19);
        panel(2,2,276,229,GOLD);
        panel(4,4,274,227,0xff252b29);
        panel(5,5,273,24,0xff414741);
        panel(6,24,272,25,GOLD);
        panel(137,47,270,140,0xff67503b);
        panel(139,48,268,138,PAPER);
        panel(145,107,263,125,0xff4a382c);

        for(int i=0;i<TABS.length;i++){
            int left=8+i*TAB_STEP;
            panel(left,29,left+TAB_WIDTH,44,tab==i?0xff66523b:over(x,y,left,29,TAB_WIDTH,15)?0xff434f43:SLATE);
            panel(left,43,left+TAB_WIDTH,44,tab==i?GOLD:0xff55635b);
        }
        for(int row=0;row<rows();row++){
            int id=id(row), top=47+row*19;
            boolean pick=selected==id;
            panel(8,top,133,top+18,pick?0xff606249:over(x,y,8,top,125,18)?0xff434f43:SLATE);
            panel(8,top,10,top+18,pick?GOLD:id==GoblinShopMenu.RARE?0xff805f44:0xff48594e);
            panel(107,top+2,130,top+16,0xff282d29);
        }
        if(pages()>1){
            pager(8,x,y,page>0);
            pager(115,x,y,page+1<pages());
        }
        boolean enabled=actionEnabled();
        int fill=!enabled?0xff876f56:over(x,y,146,108,116,16)?0xff9f6237:0xff825031;
        panel(146,108,262,124,fill);
        panel(147,108,261,109,enabled?0xffc28e54:0xffae9572);
        panel(8,142,270,143,GOLD);
        panel(53,148,223,227,0xff4f574b);
        for(int row=0;row<3;row++)for(int col=0;col<9;col++)well(58+col*18,152+row*18);
        for(int col=0;col<9;col++)well(58+col*18,210);
    }

    @Override protected void drawGuiContainerForegroundLayer(int x,int y){
        fontRenderer.drawString(tr("title"),12,11,SAND);
        for(int i=0;i<TABS.length;i++)center(tr(TABS[i]),8+TAB_WIDTH/2+i*TAB_STEP,33,tab==i?SAND:LIGHT);
        fontRenderer.drawString(tr("inventory"),12,152,LIGHT);
        String money=Integer.toString(menu.balance());
        fontRenderer.drawString(money,245-fontRenderer.getStringWidth(money),11,SAND);
        for(int row=0;row<rows();row++){
            int id=id(row), top=47+row*19;
            GoblinShopMenu.Offer offer=menu.offer(id);
            if(offer==null)continue;
            boolean locked=menu.unavailable(id);
            String label=id==GoblinShopMenu.RARE?tr("rare_row"):id==0?tr("pick.short"):tr(offer.key+".name");
            fontRenderer.drawString(fontRenderer.trimStringToWidth(label,76),29,top+6,
                    locked?0xff9e9476:id==GoblinShopMenu.RARE?SAND:0xffe6e2c7);
            String price=locked?"—":"×"+offer.cost.getCount();
            center(price,118,top+6,locked?0xff998465:SAND);
        }
        if(pages()>1){
            center("<",17,128,page>0?SAND:LIGHT);
            center(">",124,128,page+1<pages()?SAND:LIGHT);
            String counter=(page+1)+"/"+pages();
            String category=decor()?tr("decor.page."+page):
                tab==GoblinShopMenu.BUY_TAB&&id(0)>=GoblinShopMenu.POTION_START?
                    tr(id(0)==GoblinShopMenu.ORE_EYE_DEAL?"ore_eye.page":id(0)>=GoblinShopMenu.BREW_START?"brew.page":"potion.page"):"";
            center(category.isEmpty()?counter:category+" · "+counter,70,128,LIGHT);
        }else if(orders()){
            center(tr("order.limit"),70,128,LIGHT);
        }else if(smelting()){
            center(tr("smelt_limit"),70,128,LIGHT);
        }
        GoblinShopMenu.Offer offer=menu.offer(selected);
        if(offer!=null){
            boolean rare=selected==GoblinShopMenu.RARE, locked=menu.unavailable(selected);
            fontRenderer.drawString(fontRenderer.trimStringToWidth(tr(offer.key+".name"),116),146,52,INK);
            fontRenderer.drawString(fontRenderer.trimStringToWidth(tr(offer.key+".detail"),116),146,64,0xff694e36);
            if(orders()){
                center("←",192,80,INK);
            }else if(purchaseTab()||smelting()){
                String stock=smelting()?locked?tr("smelt_used"):I18n.format(KEY+"smelt_fee",GoblinShopMenu.SMELT_FEE):rare?tr(locked?"sold_out":"one"):tr(decor()||selected>=GoblinShopMenu.BREW_START?"decor.exclusive":"in_stock");
                int sw=Math.min(84,fontRenderer.getStringWidth(stock));
                fontRenderer.drawString(fontRenderer.trimStringToWidth(stock,84),261-sw,80,locked?0xff993a25:0xff44543c);
            }else{
                String ask=tr("cost")+ " ×"+offer.cost.getCount();
                fontRenderer.drawString(fontRenderer.trimStringToWidth(ask,95),166,80,INK);
            }
            String price=smelting()?I18n.format(KEY+"smelt_yield",offer.cost.getCount(),offer.goods[0].getCount()):
                I18n.format(KEY+(purchaseTab()?"gold_cost":"payout"),purchaseTab()?offer.cost.getCount():offer.goods[0].getCount());
            if(!orders())fontRenderer.drawString(price,146,96,0xff59412d);
            else {
                center(tr("order.reward"),offer.goods.length==1?155:166,95,INK);
                center(tr("order.inputs"),228,95,INK);
            }
            String action=orders()?tr(locked?(menu.orderState()==2?"order.used":"order.closed"):"order.deliver"):locked?tr(smelting()?"smelt_used":"sold_out"):tr(purchaseTab()?"purchase":smelting()?"smelt":"sell");
            center(action,204,113,actionEnabled()?0xffffe2ac:0xffecd4ab);
            center(fontRenderer.trimStringToWidth(status(offer),119),204,128,0xff673a2c);
        }
        GlStateManager.color(1,1,1,1);
        RenderHelper.enableGUIStandardItemLighting();
        icon(GoblinShopMenu.currency(1),248,6,false);
        for(int row=0;row<rows();row++){
            GoblinShopMenu.Offer line=menu.offer(id(row));
            if(line!=null)icon(purchaseTab()||orders()?line.goods[0]:line.cost,12,48+row*19,false);
        }
        if(offer!=null)for(int i=0;i<offer.goods.length;i++)icon(offer.goods[i],147+i*21,75,true);
        if(orders()&&offer!=null){
            icon(offer.cost,205,76,true);
            icon(offer.extra,235,76,true);
        }
        RenderHelper.disableStandardItemLighting();
    }

    private String status(GoblinShopMenu.Offer offer){
        if(orders()){
            if(menu.status()==GoblinShopMenu.ORDER_DONE)return tr("order.done");
            if(menu.orderState()==2)return tr("next_night");
            if(menu.orderState()==0)return tr("order.night");
            if(menu.status()==GoblinShopMenu.FULL)return tr("full");
            if(menu.count(offer)<offer.cost.getCount()||menu.countExtra(offer)<offer.extra.getCount())return tr("order.missing");
            return "";
        }
        if(menu.status()==GoblinShopMenu.SMELTED&&smelting())return tr("smelt_done");
        if(menu.unavailable(selected))return tr(smelting()?"smelt_tomorrow":"next_night");
        if(menu.status()==GoblinShopMenu.FULL)return tr("full");
        if(menu.status()==GoblinShopMenu.BOUGHT&&purchaseTab())return tr("bought");
        if(menu.status()==GoblinShopMenu.SOLD&&tab==GoblinShopMenu.SELL_TAB)return tr("sold");
        if(menu.count(offer)<offer.cost.getCount())return tr(purchaseTab()?"low_money":smelting()?"low_ore":"low_items");
        if(smelting()&&(menu.status()==GoblinShopMenu.LOW_FEE||menu.balance()<GoblinShopMenu.SMELT_FEE))
            return I18n.format(KEY+"low_smelt_fee",GoblinShopMenu.SMELT_FEE);
        return "";
    }

    private boolean actionEnabled(){
        GoblinShopMenu.Offer offer=menu.offer(selected);
        return offer!=null&&!menu.unavailable(selected)&&menu.count(offer)>=offer.cost.getCount()
            &&(!orders()||menu.countExtra(offer)>=offer.extra.getCount())
            &&(!smelting()||menu.balance()>=GoblinShopMenu.SMELT_FEE);
    }

    @Override protected void mouseClicked(int x,int y,int button) throws IOException {
        if(button==0){
            for(int i=0;i<TABS.length;i++)if(over(x,y,8+i*TAB_STEP,29,TAB_WIDTH,15)){
                if(tab!=i){tab=i;page=0;select(id(0));}
                return;
            }
            for(int i=0;i<rows();i++)if(over(x,y,8,47+i*19,125,18)){select(id(i));return;}
            if(page>0&&over(x,y,8,125,18,14)){page--;select(id(0));return;}
            if(page+1<pages()&&over(x,y,115,125,18,14)){page++;select(id(0));return;}
            if(over(x,y,146,108,116,16)){
                if(actionEnabled())mc.playerController.sendEnchantPacket(menu.windowId,selected);
                return;
            }
        }
        super.mouseClicked(x,y,button);
    }

    private void pager(int left,int x,int y,boolean allowed){
        panel(left,125,left+18,139,allowed&&over(x,y,left,125,18,14)?0xff66523b:SLATE);
        panel(left,138,left+18,139,allowed?GOLD:0xff55635b);
    }
    private void icon(ItemStack item,int x,int y,boolean count){
        itemRender.renderItemAndEffectIntoGUI(item,x,y);
        if(count)itemRender.renderItemOverlayIntoGUI(fontRenderer,item,x,y,null);
    }

    private void well(int x,int y){
        panel(x-1,y-1,x+17,y+17,0xff222a23);
        panel(x,y,x+16,y+16,0xff717467);
        panel(x,y+15,x+16,y+16,0xff939487);
    }

    private void center(String s,int x,int y,int color){fontRenderer.drawString(s,x-fontRenderer.getStringWidth(s)/2,y,color);}
    private static String tr(String s){return I18n.format(KEY+s);}
    private void panel(int x,int y,int x2,int y2,int color){drawRect(guiLeft+x,guiTop+y,guiLeft+x2,guiTop+y2,color);}
    private boolean over(int x,int y,int left,int top,int width,int height){
        return x>=guiLeft+left&&x<guiLeft+left+width&&y>=guiTop+top&&y<guiTop+top+height;
    }
}
