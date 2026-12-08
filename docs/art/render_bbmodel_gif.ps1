# Renders animations of a .bbmodel (the mod's own keyframes, textured) into a GIF preview. Not an in-game capture.
# Usage (project root): powershell -File docs/art/render_bbmodel_gif.ps1 -Model <bbmodel> -Texture <png> -Out <gif> -Anims sleep,lockpick -Invert 1
param([string]$Model="models\blockbench\thief_vagrant.bbmodel",
      [string]$Texture="src\main\resources\assets\necrocraft\textures\entity\thief_vagrant.png",
      [string]$Out="docs\art\thief_animations.gif",
      [string[]]$Anims=@("idle_armed","run_armed","attack","lockpick","steal","smoke","hurt","sleep"),
      [int]$Invert=1, [int]$Puff=0)
Add-Type -AssemblyName System.Drawing, System.Web.Extensions
$src = @'
using System; using System.IO; using System.Collections; using System.Collections.Generic; using System.Drawing; using System.Web.Script.Serialization;
public class Cube { public double[] from, to, origin, rot; public double[][] uv = new double[6][]; }
public class Group { public string name; public double[] origin, rot; public List<Cube> cubes = new List<Cube>(); public List<Group> kids = new List<Group>(); }
public class Key { public double t; public double[] v; }
public class Track { public List<Key> rot = new List<Key>(), pos = new List<Key>(), scl = new List<Key>(); }
public class Anim { public string name; public double len; public bool loop; public Dictionary<string, Track> tracks = new Dictionary<string, Track>(); }
public class Face { public double[][] p; public double depth, shade; public Color c; }
public static class Rig {
  public static Group root = new Group(); public static Dictionary<string, Anim> anims = new Dictionary<string, Anim>();
  static Bitmap tex; static double tw, th; static bool invert;
  static string[] F = { "north", "east", "south", "west", "up", "down" };
  static double D(object o) { if (o == null) return 0; var s = o as string; if (s != null) { double r; return double.TryParse(s, System.Globalization.NumberStyles.Float, System.Globalization.CultureInfo.InvariantCulture, out r) ? r : 0; } return Convert.ToDouble(o, System.Globalization.CultureInfo.InvariantCulture); }
  static double[] V(object o) { var r = new double[3]; var a = o as IList; if (a != null) for (int i = 0; i < 3 && i < a.Count; i++) r[i] = D(a[i]); return r; }
  public static void Load(string model, string texture, bool inv) {
    invert = inv; tex = new Bitmap(texture);
    var ser = new JavaScriptSerializer(); ser.MaxJsonLength = int.MaxValue;
    var j = (Dictionary<string, object>)ser.DeserializeObject(File.ReadAllText(model));
    var res = (Dictionary<string, object>)j["resolution"]; tw = D(res["width"]); th = D(res["height"]);
    var cubes = new Dictionary<string, Cube>();
    foreach (Dictionary<string, object> e in (IList)j["elements"]) {
      if (e.ContainsKey("type") && (string)e["type"] != "cube") continue;
      var c = new Cube(); c.from = V(e["from"]); c.to = V(e["to"]);
      c.origin = e.ContainsKey("origin") ? V(e["origin"]) : new double[] { (c.from[0] + c.to[0]) / 2, (c.from[1] + c.to[1]) / 2, (c.from[2] + c.to[2]) / 2 };
      c.rot = e.ContainsKey("rotation") ? V(e["rotation"]) : new double[3];
      var faces = (Dictionary<string, object>)e["faces"];
      for (int i = 0; i < 6; i++) { if (!faces.ContainsKey(F[i])) continue; var f = (Dictionary<string, object>)faces[F[i]]; if (f.ContainsKey("texture") && f["texture"] == null) continue; var uv = (IList)f["uv"]; c.uv[i] = new double[] { D(uv[0]), D(uv[1]), D(uv[2]), D(uv[3]) }; }
      cubes[(string)e["uuid"]] = c;
    }
    foreach (object ch in (IList)j["outliner"]) Attach(root, ch, cubes);
    if (j.ContainsKey("animations")) foreach (Dictionary<string, object> a in (IList)j["animations"]) {
      var an = new Anim(); an.name = (string)a["name"]; an.len = D(a["length"]); an.loop = a.ContainsKey("loop") && (string)a["loop"] == "loop";
      if (a.ContainsKey("animators")) foreach (var kv in (Dictionary<string, object>)a["animators"]) {
        var d = (Dictionary<string, object>)kv.Value; if (!d.ContainsKey("name") || !d.ContainsKey("keyframes")) continue;
        Track tr; string n = (string)d["name"]; if (!an.tracks.TryGetValue(n, out tr)) { tr = new Track(); an.tracks[n] = tr; }
        foreach (Dictionary<string, object> k in (IList)d["keyframes"]) {
          var pts = (IList)k["data_points"]; if (pts.Count == 0) continue; var p = (Dictionary<string, object>)pts[0];
          Func<string, double> g = s => p.ContainsKey(s) ? D(p[s]) : 0;
          var key = new Key { t = D(k["time"]), v = new double[] { g("x"), g("y"), g("z") } }; string ch = (string)k["channel"];
          if (ch == "rotation") { if (invert) { key.v[0] = -key.v[0]; key.v[1] = -key.v[1]; } tr.rot.Add(key); } else if (ch == "position") tr.pos.Add(key); else if (ch == "scale") tr.scl.Add(key);
        }
        tr.rot.Sort((x, y) => x.t.CompareTo(y.t)); tr.pos.Sort((x, y) => x.t.CompareTo(y.t)); tr.scl.Sort((x, y) => x.t.CompareTo(y.t));
      }
      anims[an.name] = an;
    }
  }
  static void Attach(Group parent, object child, Dictionary<string, Cube> cubes) {
    var s = child as string; if (s != null) { Cube c; if (cubes.TryGetValue(s, out c)) parent.cubes.Add(c); return; }
    var o = (Dictionary<string, object>)child; var g = new Group(); g.name = o.ContainsKey("name") ? (string)o["name"] : "";
    g.origin = o.ContainsKey("origin") ? V(o["origin"]) : new double[3]; g.rot = o.ContainsKey("rotation") ? V(o["rotation"]) : new double[3];
    if (o.ContainsKey("children")) foreach (object c in (IList)o["children"]) Attach(g, c, cubes);
    parent.kids.Add(g);
  }
  static double[] Sample(List<Key> k, double t, double len, bool loop, double[] fb) {
    if (k.Count == 0) return fb; if (k.Count == 1) return k[0].v;
    t = loop && len > 0 ? ((t % len) + len) % len : Math.Max(0, Math.Min(len, t));
    var prev = k[0]; if (t <= prev.t) return prev.v;
    for (int i = 1; i < k.Count; i++) { var n = k[i]; if (t <= n.t) { double span = n.t - prev.t, f = span <= 0 ? 1 : (t - prev.t) / span; f = f * f * (3 - 2 * f); var r = new double[3]; for (int q = 0; q < 3; q++) r[q] = prev.v[q] + (n.v[q] - prev.v[q]) * f; return r; } prev = n; }
    return prev.v;
  }
  // 4x4 matrices, column vectors, row-major
  static double[] I() { return new double[] { 1,0,0,0, 0,1,0,0, 0,0,1,0, 0,0,0,1 }; }
  static double[] Mul(double[] a, double[] b) { var r = new double[16]; for (int i = 0; i < 4; i++) for (int j = 0; j < 4; j++) { double s = 0; for (int k = 0; k < 4; k++) s += a[i*4+k] * b[k*4+j]; r[i*4+j] = s; } return r; }
  static double[] T(double x, double y, double z) { var m = I(); m[3] = x; m[7] = y; m[11] = z; return m; }
  static double[] S(double x, double y, double z) { var m = I(); m[0] = x; m[5] = y; m[10] = z; return m; }
  public static double[] RX(double d) { double a = d * Math.PI / 180, c = Math.Cos(a), s = Math.Sin(a); var m = I(); m[5] = c; m[6] = -s; m[9] = s; m[10] = c; return m; }
  public static double[] RY(double d) { double a = d * Math.PI / 180, c = Math.Cos(a), s = Math.Sin(a); var m = I(); m[0] = c; m[2] = s; m[8] = -s; m[10] = c; return m; }
  static double[] RZ(double d) { double a = d * Math.PI / 180, c = Math.Cos(a), s = Math.Sin(a); var m = I(); m[0] = c; m[1] = -s; m[4] = s; m[5] = c; return m; }
  public static double[] Tr(double x, double y, double z) { return T(x, y, z); }
  public static double[] M(double[] a, double[] b) { return Mul(a, b); }
  static double[] P(double[] m, double x, double y, double z) { return new double[] { m[0]*x+m[1]*y+m[2]*z+m[3], m[4]*x+m[5]*y+m[6]*z+m[7], m[8]*x+m[9]*y+m[10]*z+m[11] }; }
  public static List<Face> Build(Anim a, double time, double[] view) {
    var faces = new List<Face>(); DrawGroup(root, a, time, view, faces, true); return faces;
  }
  static void DrawGroup(Group g, Anim a, double time, double[] m, List<Face> faces, bool top) {
    var cur = m;
    if (!top) {
      double[] rot = (double[])g.rot.Clone(), pos = new double[3], scl = { 1, 1, 1 };
      Track tr; if (a != null && a.tracks.TryGetValue(g.name, out tr)) {
        var r = Sample(tr.rot, time, a.len, a.loop, new double[3]); var p = Sample(tr.pos, time, a.len, a.loop, new double[3]); var s = Sample(tr.scl, time, a.len, a.loop, new double[] { 1, 1, 1 });
        for (int i = 0; i < 3; i++) { rot[i] += r[i]; pos[i] = p[i]; scl[i] = s[i]; }
      }
      cur = Mul(m, T(g.origin[0] + pos[0], g.origin[1] + pos[1], g.origin[2] + pos[2]));
      if (rot[2] != 0) cur = Mul(cur, RZ(rot[2])); if (rot[1] != 0) cur = Mul(cur, RY(rot[1])); if (rot[0] != 0) cur = Mul(cur, RX(rot[0]));
      cur = Mul(cur, S(scl[0], scl[1], scl[2])); cur = Mul(cur, T(-g.origin[0], -g.origin[1], -g.origin[2]));
    }
    foreach (var c in g.cubes) DrawCube(c, cur, faces);
    foreach (var k in g.kids) DrawGroup(k, a, time, cur, faces, false);
  }
  static void DrawCube(Cube c, double[] m, List<Face> faces) {
    var cur = m;
    if (c.rot[0] != 0 || c.rot[1] != 0 || c.rot[2] != 0) {
      cur = Mul(cur, T(c.origin[0], c.origin[1], c.origin[2])); if (c.rot[2] != 0) cur = Mul(cur, RZ(c.rot[2])); if (c.rot[1] != 0) cur = Mul(cur, RY(c.rot[1])); if (c.rot[0] != 0) cur = Mul(cur, RX(c.rot[0]));
      cur = Mul(cur, T(-c.origin[0], -c.origin[1], -c.origin[2]));
    }
    double x1 = c.from[0], y1 = c.from[1], z1 = c.from[2], x2 = c.to[0], y2 = c.to[1], z2 = c.to[2];
    double[][] q = {
      new[]{x2,y2,z1, x1,y2,z1, x1,y1,z1, x2,y1,z1}, new[]{x2,y2,z2, x2,y2,z1, x2,y1,z1, x2,y1,z2}, new[]{x1,y2,z2, x2,y2,z2, x2,y1,z2, x1,y1,z2},
      new[]{x1,y2,z1, x1,y2,z2, x1,y1,z2, x1,y1,z1}, new[]{x1,y2,z1, x2,y2,z1, x2,y2,z2, x1,y2,z2}, new[]{x1,y1,z2, x2,y1,z2, x2,y1,z1, x1,y1,z1} };
    for (int i = 0; i < 6; i++) {
      if (c.uv[i] == null) continue; var f = new Face(); f.p = new double[4][];
      for (int k = 0; k < 4; k++) f.p[k] = P(cur, q[i][k*3], q[i][k*3+1], q[i][k*3+2]);
      double ux = (c.uv[i][0] + c.uv[i][2]) / 2, uy = (c.uv[i][1] + c.uv[i][3]) / 2;
      int px = (int)Math.Max(0, Math.Min(tex.Width - 1, ux / tw * tex.Width)), py = (int)Math.Max(0, Math.Min(tex.Height - 1, uy / th * tex.Height));
      var col = tex.GetPixel(px, py); if (col.A < 40) continue; f.c = col;
      var a = f.p[0]; var b = f.p[1]; var d = f.p[3];
      double[] e1 = { b[0]-a[0], b[1]-a[1], b[2]-a[2] }, e2 = { d[0]-a[0], d[1]-a[1], d[2]-a[2] };
      double nx = e1[1]*e2[2]-e1[2]*e2[1], ny = e1[2]*e2[0]-e1[0]*e2[2], nz = e1[0]*e2[1]-e1[1]*e2[0]; double l = Math.Sqrt(nx*nx+ny*ny+nz*nz); if (l < 1e-9) continue;
      f.shade = (nx/l*.4 + ny/l*.8 + nz/l*.45); faces.Add(f);
    }
  }
}
public static class Gif {
  static void W(Stream s, int v){ s.WriteByte((byte)(v&255)); s.WriteByte((byte)(v>>8)); }
  static byte[] Lzw(byte[] px){
    int clear=256, eoi=257, size=9, next=258; var dict=new Dictionary<long,int>(); int cur=0, bits=0; var outb=new List<byte>();
    Action<int> put = code => { cur |= code<<bits; bits+=size; while(bits>=8){ outb.Add((byte)(cur&255)); cur>>=8; bits-=8; } };
    put(clear); int prefix=px[0];
    for(int i=1;i<px.Length;i++){ int c=px[i]; long key=((long)prefix<<8)|(uint)c; int v;
      if(dict.TryGetValue(key,out v)) prefix=v; else { put(prefix); if(next<4096){ dict[key]=next++; if(next>(1<<size) && size<12) size++; } else { put(clear); dict.Clear(); next=258; size=9; } prefix=c; } }
    put(prefix); put(eoi); if(bits>0) outb.Add((byte)(cur&255)); return outb.ToArray();
  }
  static readonly int[] L = { 0, 28, 60, 110, 170, 255 };
  static int Q(int v){ int best=0, bd=999; for(int i=0;i<6;i++){ int d=Math.Abs(L[i]-v); if(d<bd){bd=d;best=i;} } return best; }
  public static void Save(string path, List<Bitmap> frames, int delayCs){
    int w=frames[0].Width, h=frames[0].Height;
    using(var f=File.Create(path)){
      var hd=System.Text.Encoding.ASCII.GetBytes("GIF89a"); f.Write(hd,0,6); W(f,w); W(f,h); f.WriteByte(0xF7); f.WriteByte(0); f.WriteByte(0);
      for(int i=0;i<256;i++){ f.WriteByte((byte)(i<216?L[i/36]:0)); f.WriteByte((byte)(i<216?L[(i/6)%6]:0)); f.WriteByte((byte)(i<216?L[i%6]:0)); }
      var app=System.Text.Encoding.ASCII.GetBytes("NETSCAPE2.0"); f.WriteByte(0x21); f.WriteByte(0xFF); f.WriteByte(11); f.Write(app,0,11); f.WriteByte(3); f.WriteByte(1); W(f,0); f.WriteByte(0);
      foreach(var bmp in frames){
        var px=new byte[w*h];
        for(int y=0;y<h;y++) for(int x=0;x<w;x++){ var c=bmp.GetPixel(x,y); px[y*w+x]=(byte)(Q(c.R)*36+Q(c.G)*6+Q(c.B)); }
        f.WriteByte(0x21); f.WriteByte(0xF9); f.WriteByte(4); f.WriteByte(0); W(f,delayCs); f.WriteByte(0); f.WriteByte(0);
        f.WriteByte(0x2C); W(f,0); W(f,0); W(f,w); W(f,h); f.WriteByte(0); f.WriteByte(8);
        var d=Lzw(px); for(int p=0;p<d.Length;p+=255){ int n=Math.Min(255,d.Length-p); f.WriteByte((byte)n); f.Write(d,p,n); } f.WriteByte(0);
      }
      f.WriteByte(0x3B);
    }
  }
}
'@
Add-Type -TypeDefinition $src -ReferencedAssemblies System.Drawing, System.Web.Extensions
$root=(Get-Location).Path
[Rig]::Load("$root\$Model","$root\$Texture",[bool]$Invert)
$W=260;$H=300;$frames=New-Object 'System.Collections.Generic.List[System.Drawing.Bitmap]'
$font=New-Object Drawing.Font 'Arial',11
foreach($name in $Anims){
  $a=[Rig]::anims[$name]; if($null -eq $a){ Write-Host "missing $name"; continue }
  $dur= if($a.loop){ [math]::Max(2.0,$a.len) } else { $a.len + .5 }
  if($Puff){ $dur=2.8 }
  $n=[int]($dur*20)
  for($f=0;$f -lt $n;$f++){
    $t=$f/20.0
    # view: yaw 150 (front-ish), pitch 15; sleeping is drawn lying down as the renderer does
    $view=[Rig]::M([Rig]::RX(-15),[Rig]::RY(145))
    $view=[Rig]::M($view,[Rig]::Tr(0,0,0))
    if($name -eq 'sleep'){ $view=[Rig]::M($view,[Rig]::M([Rig]::Tr(0,2,0),[Rig]::RX(-90))) }
    $faces=[Rig]::Build($a,$t,$view)
    $bmp=New-Object Drawing.Bitmap $W,$H; $g=[Drawing.Graphics]::FromImage($bmp); $g.SmoothingMode='None'
    $g.Clear([Drawing.Color]::FromArgb(24,20,34)); $g.FillRectangle((New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(40,34,50))),0,248,$W,52)
    $scale=4.2; $cx=$W/2; $cy=246
    $list=foreach($fc in $faces){ $d=0; foreach($p in $fc.p){ $d+=$p[2] }; [pscustomobject]@{d=$d/4;f=$fc} }
    foreach($it in ($list|Sort-Object d -Descending)){
      $fc=$it.f; $pts=@(); foreach($p in $fc.p){ $pts+= New-Object Drawing.PointF ([single]($cx+$p[0]*$scale)),([single]($cy-$p[1]*$scale)) }
      $sh=[math]::Max(.45,[math]::Min(1.1,.7+[math]::Abs($fc.shade)*.4));
      $c=[Drawing.Color]::FromArgb([math]::Min(255,[int]($fc.c.R*$sh)),[math]::Min(255,[int]($fc.c.G*$sh)),[math]::Min(255,[int]($fc.c.B*$sh)))
      $g.FillPolygon((New-Object Drawing.SolidBrush $c),[Drawing.PointF[]]$pts)
    }
    if($Puff -and $t -ge .4){
      # sketch of the in-game particles: burst, ring, hanging cloud; he is invisible for two seconds
      $u=$t-.4
      if($u -lt 2.0){ $g.FillRectangle((New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(24,20,34))),0,40,$W,208) }
      $rnd=New-Object Random 3
      for($k=0;$k -lt 70;$k++){ $an=$rnd.NextDouble()*6.283; $r=(20+$rnd.Next(55))*[math]::Min(1,.35+$u*2.2); $yy=170-$rnd.Next(110)*[math]::Min(1,.4+$u*2)-$u*14
        $al=[int](230*[math]::Max(0,1-$u/(1.3+$rnd.NextDouble()))); $sz=14+$rnd.Next(22)+$u*10; $v=70+$rnd.Next(90)
        if($al -gt 8){ $g.FillRectangle((New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb($al,$v,$v,$v))),[single](130+[math]::Cos($an)*$r-$sz/2),[single]($yy+[math]::Sin($an)*$r*.3),[single]$sz,[single]$sz) } }
      if($u -lt .6){ for($k=0;$k -lt 24;$k++){ $an=$k*.2618; $r=20+$u*190; $g.FillRectangle([Drawing.Brushes]::Gainsboro,[single](130+[math]::Cos($an)*$r),[single](240+[math]::Sin($an)*$r*.18),8,8) } }
      if($u -lt .12){ $g.FillEllipse((New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(220,255,250,220))),60,90,140,130) }
    }
    $g.DrawString($name,$font,[Drawing.Brushes]::White,8,6)
    $g.DrawString('макет по данным анимаций',(New-Object Drawing.Font 'Arial',8),[Drawing.Brushes]::Gray,8,24)
    $g.Dispose(); $frames.Add($bmp)
  }
}
[Gif]::Save("$root\$Out",$frames,5)
"frames: "+$frames.Count+" size: "+(Get-Item "$root\$Out").Length
