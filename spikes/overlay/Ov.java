import android.graphics.*; import android.view.*; import java.lang.reflect.*;
public class Ov { 
 static int stackOf(String name) throws Exception { Class<?> g=Class.forName("android.hardware.display.DisplayManagerGlobal"); Object o=g.getMethod("getInstance").invoke(null);
  int[] ids=(int[])g.getMethod("getDisplayIds").invoke(o); for(int id:ids){Object i=g.getMethod("getDisplayInfo",int.class).invoke(o,id); if(i==null)continue; String n=String.valueOf(i.getClass().getField("name").get(i)); int ls=i.getClass().getField("layerStack").getInt(i); System.out.println(id+" "+n+" stack "+ls+" "+i.getClass().getField("logicalWidth").getInt(i)+"x"+i.getClass().getField("logicalHeight").getInt(i)); if(n.equals(name)) return ls;} return -1; }
 public static void main(String[] a) throws Exception {
  android.os.Looper.prepareMainLooper(); int ls=stackOf("Dashboard"); System.out.println("layerStack "+ls); if(a.length>1) ls=Integer.parseInt(a[1]); if(ls<0) System.exit(1);
  int w=465,h=169; SurfaceControl sc=new SurfaceControl.Builder().setName("CardroidSlot").setBufferSize(w,h).setFormat(PixelFormat.TRANSLUCENT).build();
  SurfaceControl.Transaction t=new SurfaceControl.Transaction(); Method sl=SurfaceControl.Transaction.class.getMethod("setLayerStack",SurfaceControl.class,int.class); sl.invoke(t,sc,ls);
  t.setLayer(sc,Integer.MAX_VALUE-10); t.setPosition(sc,0,0); t.setVisibility(sc,true); t.apply();
  Surface s=new Surface(sc); Bitmap bm=BitmapFactory.decodeFile("/data/local/tmp/slot.png"); System.out.println("bm "+bm); long end=System.currentTimeMillis()+Integer.parseInt(a[0])*1000; int n=0; Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); RectF r=new RectF(0,0,w,h);
  while(System.currentTimeMillis()<end){ Canvas c=s.lockHardwareCanvas(); c.drawColor(0,PorterDuff.Mode.CLEAR); p.setStyle(Paint.Style.FILL); p.setColor(0xFF26282B); c.drawRoundRect(r,24,24,p);
   p.setColor(0xFF1B8F4A); c.drawRect(20,20,20+(n%40)*10,60,p); c.drawBitmap(bm,0,0,null);
   s.unlockCanvasAndPost(c); n++; Thread.sleep(250);} 
  t.reparent(sc,null).apply(); System.out.println("done "+n); System.exit(0);} }
