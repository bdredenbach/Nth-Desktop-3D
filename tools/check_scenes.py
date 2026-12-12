"""Compile and render the shipped scene shader on a surfaceless EGL/GLES context.
Linux development check; needs Mesa EGL and Pillow. Does not replace device tests.
"""
import ctypes as C
import json
import os
from pathlib import Path
import sys
os.environ.setdefault('EGL_PLATFORM', 'surfaceless')
os.environ.setdefault('LIBGL_ALWAYS_SOFTWARE', '1')
from PIL import Image

root = Path(__file__).resolve().parents[1]
out = Path(sys.argv[1]) if len(sys.argv) > 1 else root / 'build/scene-check'
out.mkdir(parents=True, exist_ok=True)
e = C.CDLL('libEGL.so.1')
I, F, P, U = C.c_int, C.c_float, C.c_void_p, C.c_uint

def egl(name, result, args):
    f = getattr(e, name); f.restype = result; f.argtypes = args; return f
get_display = egl('eglGetDisplay', P, [P])
initialize = egl('eglInitialize', I, [P, C.POINTER(I), C.POINTER(I)])
choose = egl('eglChooseConfig', I, [P, C.POINTER(I), C.POINTER(P), I, C.POINTER(I)])
create_surface = egl('eglCreatePbufferSurface', P, [P, P, C.POINTER(I)])
create_context = egl('eglCreateContext', P, [P, P, P, C.POINTER(I)])
make_current = egl('eglMakeCurrent', I, [P, P, P, P])
get_proc = egl('eglGetProcAddress', P, [C.c_char_p])
d = get_display(None); major, minor = I(), I()
assert initialize(d, C.byref(major), C.byref(minor)), 'EGL initialization failed'
config, count = P(), I()
assert choose(d, (I*13)(0x3024,8,0x3023,8,0x3022,8,0x3033,1,0x3040,4,0x3038,0,0), C.byref(config), 1, C.byref(count)) and count.value
width, height = 540, 1000
surface = create_surface(d, config, (I*5)(0x3057,max(width,height),0x3056,max(width,height),0x3038))
context = create_context(d, config, None, (I*3)(0x3098,2,0x3038))
assert context and surface and make_current(d,surface,surface,context), 'GLES context failed'

def gl(name, result, *args):
    address = get_proc(name.encode()); assert address, name
    return C.CFUNCTYPE(result, *args)(address)
get_string=gl('glGetString', C.c_char_p, U)
create_shader=gl('glCreateShader', U,U)
shader_source=gl('glShaderSource',None,U,I,C.POINTER(C.c_char_p),C.POINTER(I))
compile_shader=gl('glCompileShader',None,U)
get_shader=gl('glGetShaderiv',None,U,U,C.POINTER(I))
shader_log=gl('glGetShaderInfoLog',None,U,I,C.POINTER(I),C.c_char_p)
create_program=gl('glCreateProgram',U)
attach=gl('glAttachShader',None,U,U)
link=gl('glLinkProgram',None,U)
get_program=gl('glGetProgramiv',None,U,U,C.POINTER(I))
use=gl('glUseProgram',None,U)
attribute=gl('glGetAttribLocation',I,U,C.c_char_p)
uniform=gl('glGetUniformLocation',I,U,C.c_char_p)
u1=gl('glUniform1f',None,I,F);u2=gl('glUniform2f',None,I,F,F);u3v=gl('glUniform3fv',None,I,I,C.POINTER(F))
vertex=gl('glVertexAttribPointer',None,U,I,U,U,I,P)
enable=gl('glEnableVertexAttribArray',None,U)
viewport=gl('glViewport',None,I,I,I,I)
draw=gl('glDrawArrays',None,U,I,I)
read=gl('glReadPixels',None,I,I,I,I,U,U,P)
error=gl('glGetError',U)
finish=gl('glFinish',None)

def shader(kind, text):
    q=create_shader(kind); src=C.c_char_p(text.encode());shader_source(q,1,C.byref(src),None);compile_shader(q)
    ok=I();get_shader(q,0x8B81,C.byref(ok))
    if not ok.value:
        msg=C.create_string_buffer(10000);shader_log(q,10000,None,msg);raise AssertionError(msg.value.decode())
    return q
def read_scene_shader(name):
    assets=root/'app/src/main/assets'
    source=(assets/name).read_text()
    for filename in ('spatial.glsl','drizzle.glsl','bayou.glsl','dunes.glsl','oil.glsl','wildflowers.glsl'):
        include=f'#include "{filename}"'
        if include in source:source=source.replace(include,(assets/filename).read_text())
    return source

vs='attribute vec2 position;void main(){gl_Position=vec4(position,0,1);}'
p=create_program();attach(p,shader(0x8B31,vs));attach(p,shader(0x8B30,read_scene_shader('scene.frag')));link(p)
ok=I();get_program(p,0x8B82,C.byref(ok));assert ok.value,'Program link failed'
use(p)
gen_textures=gl('glGenTextures',None,I,C.POINTER(U));active_texture=gl('glActiveTexture',None,U)
bind_texture=gl('glBindTexture',None,U,U);texture_parameter=gl('glTexParameteri',None,U,U,I)
texture_image=gl('glTexImage2D',None,U,I,I,I,I,I,U,U,P);u1i=gl('glUniform1i',None,I,I)
textures=(U*8)();gen_textures(8,textures)
def upload_texture(unit,filename):
    image=Image.open(root/f'app/src/main/res/drawable-nodpi/{filename}.webp').convert('RGBA')
    mipmap=filename in ('spatial_trail','spatial_wildlife','wildflower_sprigs','wildflower_insects')
    if mipmap:image=Image.frombytes('RGBA',image.size,image.convert('RGBa').tobytes())
    upload_image(unit,image)
    if mipmap:
        gl('glGenerateMipmap',None,U)(0x0DE1)
        texture_parameter(0x0DE1,0x2801,0x2703)
def upload_image(unit,image):
    active_texture(0x84C0+unit);bind_texture(0x0DE1,textures[unit])
    for key,value in [(0x2801,0x2601),(0x2800,0x2601),(0x2802,0x812F),(0x2803,0x812F)]:texture_parameter(0x0DE1,key,value)
    data=(C.c_ubyte*(image.width*image.height*4)).from_buffer_copy(image.tobytes())
    texture_image(0x0DE1,0,0x1908,image.width,image.height,0,0x1908,0x1401,C.cast(data,P))
for unit,(name,filename) in enumerate([('pondBed','pond_bed'),('koiFish','koi_fish'),('reefWater','reef_water'),('jellyfish','jellyfish'),('glassSky','glass_sky'),('focusCity','focus_city'),('iceMaterial','ice_material'),('lavaMaterial','lava_material')]):
    if unit not in (3,4,6,7):upload_texture(unit,filename)
    u1i(uniform(p,name.encode()),unit)
shared_bank=-1
def set_mode(chosen):
    global shared_bank
    bank=2 if chosen==0 else 3 if chosen==1 else int(chosen in (2,5,7,10))
    if bank!=shared_bank:
        names=('spatial_foreground','spatial_environment','spatial_trail','spatial_wildlife') if bank==2 else ('optical_frame','alpine_foreground','celestial_material','celestial_sky') if bank==1 else ('jellyfish','glass_sky','ice_material','lava_material')
        if bank==3:upload_texture(4,'gravity_chamber')
        else:
            for unit,name in zip((3,4,6,7),names):upload_texture(unit,name)
        if bank==2:upload_texture(5,'spatial_relief')
        elif shared_bank==2:upload_texture(5,'focus_city')
        shared_bank=bank
    u1(uniform(p,b'mode'),chosen)
quad=(F*8)(-1,-1,1,-1,-1,1,1,1);a=attribute(p,b'position');enable(a);vertex(a,2,0x1406,0,0,C.cast(quad,P));viewport(0,0,width,height)
u2(uniform(p,b'resolution'),width,height)
u3v(uniform(p,b'touches[0]'),4,(F*12)(0,0,-100,0,0,-100,0,0,-100,0,0,-100))
for name,value in [('clockTime',20),('motion',1),('fishCount',5),('fishSpeed',.6),('rippleEnabled',1),('shadowEnabled',1),('waterLight',.75)]:u1(uniform(p,name.encode()),value)
results=[]
for mode in range(11):
    set_mode(mode);u2(uniform(p,b'tilt'),0,0);draw(5,0,4);finish();assert error()==0
    pixels=(C.c_ubyte*(width*height*4))();read(0,0,width,height,0x1908,0x1401,pixels)
    image=Image.frombytes('RGBA',(width,height),bytes(pixels)).transpose(Image.Transpose.FLIP_TOP_BOTTOM).convert('RGB')
    assert len(image.getcolors(width*height) or [])>100,'Scene is blank or uniform'
    image.save(out/f'mode-{mode}.png');results.append({'mode':mode,'center':image.getpixel((width//2,height//2))})
# Compare the Android single-scene program with the original dynamic shader on the
# same textures, clock and viewport. Detect missing samplers and lost visual detail.
import numpy as np
for mode in range(11):
    use(p)
    set_mode(mode)
    specialized=create_program()
    attach(specialized,shader(0x8B31,vs))
    attach(specialized,shader(0x8B30,f'#define SCENE {mode}\n'+read_scene_shader('scene.frag')))
    link(specialized)
    get_program(specialized,0x8B82,C.byref(ok))
    assert ok.value,f'Scene {mode} failed to link'
    use(specialized)
    for unit,name in enumerate(('pondBed','koiFish','reefWater','jellyfish','glassSky','focusCity','iceMaterial','lavaMaterial')):
        u1i(uniform(specialized,name.encode()),unit)
    a_scene=attribute(specialized,b'position')
    enable(a_scene)
    vertex(a_scene,2,0x1406,0,0,C.cast(quad,P))
    u2(uniform(specialized,b'resolution'),width,height)
    u3v(uniform(specialized,b'touches[0]'),4,(F*12)(0,0,-100,0,0,-100,0,0,-100,0,0,-100))
    for name,value in [('clockTime',20),('motion',1),('fishCount',5),('fishSpeed',.6),('rippleEnabled',1),('shadowEnabled',1),('waterLight',.75)]:
        u1(uniform(specialized,name.encode()),value)
    draw(5,0,4);finish()
    read(0,0,width,height,0x1908,0x1401,pixels)
    assert error()==0
    rendered=np.frombuffer(bytes(pixels),np.uint8).reshape(height,width,4)[::-1,:,:3].astype(int)
    original=np.asarray(Image.open(out/f'mode-{mode}.png')).astype(int)
    delta=np.abs(rendered-original)
    assert delta.mean()<0.5 and np.mean(np.max(delta,axis=2)>8)<0.005, f'Scene {mode} differs from original'
print('All eleven single-scene programs match the original reference renders.',flush=True)
use(p)
# New scenes must animate, freeze with ambient motion disabled, and respond to tilt.
for mode in (0,*range(2,11)):
    def frame(time, moving, x=0, y=0):
        set_mode(mode);u1(uniform(p,b'clockTime'),time);u1(uniform(p,b'motion'),moving);u2(uniform(p,b'tilt'),x,y)
        draw(5,0,4);finish();assert error()==0
        pixels=(C.c_ubyte*(width*height*4))();read(0,0,width,height,0x1908,0x1401,pixels)
        return bytes(pixels)
    paused=frame(2,0)
    assert paused==frame(45,0),'Reduced-motion scene is still animating'
    assert frame(2,1)!=frame(45,1),'Ambient scene is static'
    assert paused!=frame(2,0,.6,-.3),'Parallax scene ignores tilt'
# Fish controls change the textured animals, rather than only changing their caption.
set_mode(3);u1(uniform(p,b'motion'),1);u1(uniform(p,b'clockTime'),20);u2(uniform(p,b'tilt'),0,0)
def aquatic_frame():
    draw(5,0,4);finish();assert error()==0
    data=(C.c_ubyte*(width*height*4))();read(0,0,width,height,0x1908,0x1401,data)
    return bytes(data)
u1(uniform(p,b'fishCount'),3);few=aquatic_frame();u1(uniform(p,b'fishCount'),7);assert few!=aquatic_frame(),'Fish count does not affect rendering'
u1(uniform(p,b'fishCount'),5);u1(uniform(p,b'fishSpeed'),.3);slow=aquatic_frame();u1(uniform(p,b'fishSpeed'),1.2);assert slow!=aquatic_frame(),'Fish speed does not affect rendering'
u1(uniform(p,b'fishSpeed'),.6)
# Isolate new light from animal movement: compare lit/unlit differences at equal times.
def check_lakeshore():
    set_mode(0)
    u1(uniform(p,b'motion'),1)
    u2(uniform(p,b'tilt'),0,0)
    def capture(t):
        u1(uniform(p,b'clockTime'),t)
        return np.frombuffer(aquatic_frame(),dtype=np.uint8).reshape(height,width,4)[::-1,:,:3].astype(int)
    visits=((9,16),(90,96),(163,167.5))
    samples=[t for pair in visits for t in pair]+[45]
    seen={t:capture(t) for t in samples}
    upload_image(7,Image.new('RGBA',(4,3)))
    for near,far in visits:
        bounds=[]
        for t in (near,far):
            diff=np.max(np.abs(seen[t]-capture(t)),axis=2)>6
            ys,xs=np.where(diff)
            assert len(xs)>20 and xs.max()<width*.5,'Wildlife missing from left trail'
            bounds.append((xs.mean(),ys.mean(),len(xs)))
        assert bounds[1][0]>bounds[0][0] and bounds[1][1]<bounds[0][1]-90 and bounds[1][2]<bounds[0][2]/2,'Visitor does not recede along the path'
    assert np.array_equal(seen[45],capture(45)),'Wildlife visible between visits'
    upload_texture(7,'spatial_wildlife')
    # Remove only the reflection normals, preserving the same waves, bank and camera.
    material=np.array(Image.open(root/'app/src/main/res/drawable-nodpi/spatial_relief.webp').convert('RGBA'))
    material[:,:,1:3]=0
    matte=Image.fromarray(material)
    for tilt in (-.7,.7):
        u2(uniform(p,b'tilt'),tilt,0)
        original=capture(15.9)
        upload_image(5,matte)
        sheen=np.max(np.abs(original-capture(15.9)),axis=2)
        assert np.count_nonzero(sheen[height*4//5:]>4)>100,'Wet pebble reflections missing'
        assert not np.any(sheen[:height//2]),'Pebble relief lights the sky'
        upload_texture(5,'spatial_relief')
    u2(uniform(p,b'tilt'),0,0)
    # The recorded gesture-navigation viewport is 1080x2424. A colored
    # border texel must never be dragged across the trees at any sensor limit.
    w,h=438,984
    viewport(0,0,w,h)
    u2(uniform(p,b'resolution'),w,h)
    def phone_frame(t):
        u1(uniform(p,b'clockTime'),t)
        draw(5,0,4);finish()
        data=(C.c_ubyte*(w*h*4))()
        read(0,0,w,h,0x1908,0x1401,data)
        assert error()==0
        return np.frombuffer(data,dtype=np.uint8).reshape(h,w,4)[::-1,:,:3].astype(int)
    # Follow actual silhouettes through the bend. Every species must move
    # left, straddle column zero, then leave the camera completely.
    stages=(.74,.94,1.04,1.10,1.12,1.14,1.16,1.18,1.20,1.30,1.45)
    for start,duration in ((2,21),(85,16.5),(159,12)):
        times=[start+s*duration for s in stages]
        def left_bank(t):
            return phone_frame(t)[int(.50*h):int(.82*h),:w//2]
        visible=[left_bank(t).copy() for t in times]
        upload_image(7,Image.new('RGBA',(4,3)))
        spans=[]
        for t,scene in zip(times,visible):
            _,xs=np.where(np.max(np.abs(scene-left_bank(t)),axis=2)>4)
            spans.append((xs.min(),xs.max()) if len(xs) else None)
        upload_texture(7,'spatial_wildlife')
        assert spans[0] and spans[1] and spans[2] and spans[0][1]>spans[1][1]>spans[2][1], 'Visitor turned the wrong way'
        assert any(span and span[0]==0 and span[1]>0 for span in spans), 'Visitor vanished before crossing the left edge'
        last=max(i for i,span in enumerate(spans) if span)
        assert all(spans[:last+1]) and spans[last][0]==0 and last<len(spans)-2, 'Visitor popped in or out at the exit'
    first=phone_frame(12)
    last=phone_frame(12.8)
    lake=np.s_[int(h*.69):int(h*.87),int(w*.62):int(w*.93)]
    delta=np.abs(first[lake]-last[lake]).max(axis=2)
    assert np.mean(delta>5)>.35,'Open-water ripples too faint'
    assert np.array_equal(first[:h//2],last[:h//2]),'Lake motion distorts the sky'
    clear=Image.new('RGBA',(1024,1024))
    marker=clear.copy()
    marker.paste((255,0,255,255),(0,0,4,1024))
    for x,y in ((-1.5,-1.5),(0,0),(1.5,1.5)):
        u2(uniform(p,b'tilt'),x,y)
        upload_image(6,clear); without=phone_frame(45)
        upload_image(6,marker)
        assert np.array_equal(without,phone_frame(45)),'Trail texture border visible on the left'
    upload_texture(6,'spatial_trail')
    u2(uniform(p,b'tilt'),0,0)
    viewport(0,0,width,height)
    u2(uniform(p,b'resolution'),width,height)

check_lakeshore()
for checked in (3,6):
    set_mode(checked);u1(uniform(p,b'fishCount'),0);u2(uniform(p,b'tilt'),0,0)
    def light_frame(time,moving,strength):
        u1(uniform(p,b'clockTime'),time);u1(uniform(p,b'motion'),moving);u1(uniform(p,b'waterLight'),strength)
        return np.frombuffer(aquatic_frame(),dtype=np.uint8).reshape(height,width,4)[::-1].astype(np.int16)
    a=light_frame(2,1,.75)-light_frame(2,1,0)
    b=light_frame(10,1,.75)-light_frame(10,1,0)
    region=np.s_[height*3//4:height,:,:3]
    assert np.mean(np.abs(a[region]))>.1,'Rock caustics are invisible'
    assert np.mean(np.abs(a[region]-b[region]))>.1,'Rock caustics do not move'
    assert np.array_equal(light_frame(2,0,.75),light_frame(45,0,.75)),'Paused aquatic light still moves'
    for time in (2,10):
        pixels=light_frame(time,1,.75).clip(0,255).astype(np.uint8)
        Image.fromarray(pixels[:,:,:3]).save(out/f'water-light-{checked}-t{time}.png')
    if checked==6:
        upper=np.s_[height//8:height//2,:,:3]
        assert np.mean(np.abs(a[upper]-b[upper]))>.1,'Jellyfish light shafts do not move'
# Maximum supported camera tilt must retain real texture detail across the top edge.
for checked in (3,6):
    set_mode(checked);u1(uniform(p,b'motion'),0)
    for tx,ty in ((1.5,1.5),(-1.5,-1.5)):
        u2(uniform(p,b'tilt'),tx,ty)
        pixels=np.frombuffer(aquatic_frame(),dtype=np.uint8).reshape(height,width,4)[::-1].astype(np.int16)
        strip=pixels[2:height//22,:,:3]
        assert np.mean(np.abs(strip[1:]-strip[:-1]))>.35,'Aquatic top edge is stretched at maximum tilt'
        Image.fromarray(pixels[:,:,:3].clip(0,255).astype(np.uint8)).save(out/f'edge-{checked}-{tx}.png')
u1(uniform(p,b'waterLight'),.75);u1(uniform(p,b'fishCount'),5)

# A bank change must restore exactly the same animals/materials at a frozen time.
u1(uniform(p,b'motion'),0);u1(uniform(p,b'clockTime'),20);u2(uniform(p,b'tilt'),0,0)
baselines={}
for checked in (0,1,3,6,4,8,9):
    set_mode(checked);baselines[checked]=aquatic_frame()
for checked in (1,2,0,3,5,6,1,0,7,4,10,8,2,9,7,6,10,0,1,3):
    set_mode(checked)
    result=aquatic_frame()
    if checked in baselines:assert result==baselines[checked],f'Scene {checked} changed after a texture-bank round trip'

# Animate the aurora while keeping the photographic mountain foreground still.
set_mode(5);u1(uniform(p,b'motion'),1)
u1(uniform(p,b'clockTime'),2);a=np.frombuffer(aquatic_frame(),dtype=np.uint8).reshape(height,width,4)[::-1].astype(np.int16)
u1(uniform(p,b'clockTime'),18);b=np.frombuffer(aquatic_frame(),dtype=np.uint8).reshape(height,width,4)[::-1].astype(np.int16)
assert np.mean(np.abs(a[:height//3,:,:3]-b[:height//3,:,:3]))>.1,'Aurora sky is static'
assert np.array_equal(a[height*4//5:,:,:3],b[height*4//5:,:,:3]),'Aurora animation moves the mountain foreground'

# Render real landscape pixels without relying on virtual device rotation.
viewport(0,0,height,width)
u2(uniform(p,b'resolution'),height,width)
for mode in range(11):
    set_mode(mode);draw(5,0,4);finish();assert error()==0
    pixels=(C.c_ubyte*(width*height*4))();read(0,0,height,width,0x1908,0x1401,pixels)
    image=Image.frombytes('RGBA',(height,width),bytes(pixels)).transpose(Image.Transpose.FLIP_TOP_BOTTOM).convert('RGB')
    assert len(image.getcolors(width*height) or [])>100,'Landscape scene is blank or uniform'
    image.save(out/f'mode-{mode}-landscape.png')
viewport(0,0,width,height)
u2(uniform(p,b'resolution'),width,height);u1(uniform(p,b'motion'),1);u1(uniform(p,b'clockTime'),20)
# Exercise tilted pond and an active touch ripple.
set_mode(3);u2(uniform(p,b'tilt'),.7,-.3);u3v(uniform(p,b'touches[0]'),4,(F*12)(.5,.5,19.7,0,0,-100,0,0,-100,0,0,-100));draw(5,0,4);finish();assert error()==0
pixels=(C.c_ubyte*(width*height*4))();read(0,0,width,height,0x1908,0x1401,pixels)
Image.frombytes('RGBA',(width,height),bytes(pixels)).transpose(Image.Transpose.FLIP_TOP_BOTTOM).save(out/'pond-tilt-ripple.png')
print(json.dumps({'renderer':get_string(0x1F01).decode(),'scenes':results,'tilted_pond_ripple':'rendered'}))

# Generate the actual CPU simulation state for the GPU rain test.
import struct
import subprocess
import tempfile
from functools import lru_cache
rain_classes=tempfile.TemporaryDirectory()
java_src=root/'app/src/main/java/com/nth/desktop3d'
subprocess.run(['javac','-d',rain_classes.name,java_src/'Drizzle.java',java_src/'GlassRain.java',java_src/'RainPane.java',
                root/'tools/RainSnapshot.java',java_src/'CanopyLeaves.java',root/'tools/CanopySnapshot.java',
                java_src/'DewWeb.java',java_src/'OrbWeaver.java',java_src/'DewWebGeometry.java',root/'tools/DewWebSnapshot.java'],check=True)

@lru_cache(maxsize=4)
def rain_sample(w,h,seconds,x,y):
    return subprocess.check_output(['java','-cp',rain_classes.name,'com.nth.desktop3d.RainSnapshot',
                                    *map(str,(w,h,seconds,x,y))])

def upload_rain(sample,program):
    cols,rows,fw,fh=struct.unpack_from('>4i',sample)
    count,=struct.unpack_from('>i',sample,16)
    centers=struct.unpack_from(f'>{count*3}f',sample,20)
    bead_start=20+count*12
    split=bead_start+cols*rows*4
    u3v(uniform(program,b'drops[0]'),count,(F*len(centers))(*centers))
    pixel_store=gl('glPixelStorei',None,U,I)
    pixel_store(0x0CF5,1)
    for unit,w,h,fmt,raw in ((6,cols,rows,0x1908,sample[bead_start:split]),(7,fw,fh,0x1909,sample[split:])):
        active_texture(0x84C0+unit)
        bind_texture(0x0DE1,textures[unit])
        for key,value in [(0x2801,0x2601),(0x2800,0x2601),(0x2802,0x812F),(0x2803,0x812F)]:
            texture_parameter(0x0DE1,key,value)
        data=(C.c_ubyte*len(raw)).from_buffer_copy(raw)
        texture_image(0x0DE1,0,fmt,w,h,0,fmt,0x1401,C.cast(data,P))
    pixel_store(0x0CF5,4)

@lru_cache(maxsize=4)
def canopy_sample(w,h,seconds,x,y,tapped):
    args=['java','-cp',rain_classes.name,'com.nth.desktop3d.CanopySnapshot',*map(str,(w,h,seconds,x,y))]
    return subprocess.check_output(args+(['tap'] if tapped else []))

def upload_canopy(sample,program):
    values=struct.unpack('>24f',sample)
    gl('glUniform4fv',None,I,I,C.POINTER(F))(uniform(program,b'leafPose[0]'),4,(F*16)(*values[:16]))
    gl('glUniform2fv',None,I,I,C.POINTER(F))(uniform(program,b'leafSurface[0]'),4,(F*8)(*values[16:]))

# Draw the same silk mesh, bead centers and spider pose used on the phone.
def make_dew_program():
    overlay=create_program()
    for kind,filename in [(0x8B31,'dew.vert'),(0x8B30,'dew.frag')]:
        attach(overlay,shader(kind,read_scene_shader(filename)))
    link(overlay)
    get_program(overlay,0x8B82,C.byref(ok))
    if not ok.value:
        msg=C.create_string_buffer(4096)
        gl('glGetProgramInfoLog',None,U,I,C.POINTER(I),C.c_char_p)(overlay,len(msg),None,msg)
        raise AssertionError(msg.value.decode())
    return overlay

def draw_dew(overlay,w,h,seconds,x,y,age):
    snapshot=subprocess.check_output(['java','-cp',rain_classes.name,'com.nth.desktop3d.DewWebSnapshot',
                                      *map(str,(w,h,seconds,x,y,age))])
    sx,sy,t,ix,iy,it=struct.unpack_from('>6f',snapshot)
    use(overlay)
    loc=lambda name: uniform(overlay,name.encode())
    u3=gl('glUniform3f',None,I,F,F,F)
    u2(loc('size'),sx,sy);u2(loc('tilt'),x,y);u1(loc('pixels'),min(w,h));u1(loc('clock'),t)
    u3(loc('impact'),ix,iy,it)
    u1i(loc('garden'),3);u1i(loc('animal'),6);u1i(loc('elm'),4)
    geom=attribute(overlay,b'geometry');edge=attribute(overlay,b'edge')
    enable(geom);enable(edge)
    gl('glEnable',None,U)(0x0BE2)
    gl('glBlendFunc',None,U,U)(0x0302,0x0303)
    offset=24
    batches=[]
    for _ in range(5):
        count,=struct.unpack_from('>i',snapshot,offset)
        data=np.frombuffer(snapshot,dtype='>f4',count=count,offset=offset+4).astype('float32')
        offset+=4+count*4
        batches.append(data)
    for layer,primitive in ((4,0),(0,4),(1,0),(2,4),(3,0)):
        data=batches[layer]
        u1i(loc('layer'),layer)
        vertex(geom,4,0x1406,0,20,P(data.ctypes.data))
        vertex(edge,1,0x1406,0,20,P(data.ctypes.data+16))
        draw(primitive,0,data.size//5)
    gl('glDisableVertexAttribArray',None,U)(geom)
    gl('glDisableVertexAttribArray',None,U)(edge)
    gl('glDisable',None,U)(0x0BE2)

# Compile the same specialized programs as SceneSurface. Save real scene-gallery thumbnails.
def check_nature(mode, texture_name):
    fragment=read_scene_shader('nature.frag')
    program=create_program()
    attach(program,shader(0x8B31,vs))
    attach(program,shader(0x8B30,f'#define SCENE {mode}\n'+fragment))
    link(program)
    get_program(program,0x8B82,C.byref(ok))
    assert ok.value,f'Nature scene {mode} failed to link'
    use(program)
    upload_texture(3,'nature_'+texture_name)
    loc=lambda name: uniform(program,name.encode())
    u1i(loc('backdrop'),3)
    upload_texture(4,'rain_sill' if mode==11 else 'nature_life')
    if mode==19:
        for unit, name, asset in ((4,'sprigs','wildflower_sprigs'),(5,'portraitField','wildflower_portrait'),(6,'pollinators','wildflower_insects'),(7,'grasses','wildflower_grasses')):
            upload_texture(unit,asset)
            u1i(loc(name),unit)
    if mode==18:
        upload_texture(4,'oil_thickness')
        u1i(loc('oilThickness'),4)
    if mode==17:
        for unit,name,filename in [(4,'duneCrests','dune_crests'),(5,'dryGrass','dune_grass'),(6,'farDesert','dune_distance'),(7,'darkling','dune_beetle')]:
            upload_texture(unit,filename)
            u1i(loc(name),unit)
    if mode==16:
        upload_texture(6,'bayou_reeds')
        upload_texture(7,'bayou_frog')
        u1i(loc('marshReeds'),6)
        u1i(loc('frogPerch'),7)
    if mode==15:
        upload_texture(4,'storm_fog')
        u1i(loc('stormFog'),4)
        upload_texture(6,'storm_sky')
        u1i(loc('stormSky'),6)
        upload_texture(7,'storm_overhang')
        u1i(loc('stormOverhang'),7)
    if mode==14:
        upload_texture(4,'watch_dial')
        upload_texture(6,'watch_leather')
        u1i(loc('leatherMap'),6)
    if mode==12:
        overlay=make_dew_program()
        upload_texture(4,'dew_elm')
        upload_texture(6,'dew_spider')
    if mode==11:
        for name,unit in [('sill',4),('beadMap',6),('waterFilm',7)]:u1i(loc(name),unit)
    if mode==13:
        for name,unit,texture in [('wildlife',4,'canopy_butterflies'),('fern',5,'canopy_fern'),('mapleTree',6,'canopy_tree'),('mapleLeaves',7,'maple_leaves')]:
            upload_texture(unit,texture)
            u1i(loc(name),unit)
    u1i(loc('wildlife'),4)
    position=attribute(program,b'position')
    enable(position)
    vertex(position,2,0x1406,0,0,C.cast(quad,P))
    u2(loc('touchPoint'),.5,.39)
    def render(w,h,seconds,x=0,y=0,age=100,tapped=False,local_time=36635,storm=(0,0,0,0),route=None,dusk=None,oil_taps=()):
        viewport(0,0,w,h)
        u2(loc('resolution'),w,h)
        u2(loc('tilt'),x,y)
        u1(loc('t'),seconds)
        u1(loc('touchAge'),age)
        if mode==18:
            taps=list(oil_taps)+[(0,0,100)]*(4-len(oil_taps))
            u3v(loc('oilTouches[0]'),4,(F*12)(*(v for tap in taps for v in tap)))
        if mode==17:u1(loc('duneDusk'),.5-.5*np.cos(seconds*2*np.pi/600) if dusk is None else dusk)
        if mode==14:u1(loc('dialTime'),local_time)
        if mode==15:
            if route is None:
                route=[(.30,.91,.65,.11),(.37,.09,.76,.83),(.08,.62,.91,.37),(.1,.3,.84,.44)][int(storm[0])%4]
            u4=gl('glUniform4f',None,I,F,F,F,F)
            u4(loc('stormEvent'),*storm)
            u4(loc('stormRoute'),*route)
        if mode==11:
            upload_rain(rain_sample(w,h,seconds,x,y),program)
        if mode==13:
            upload_canopy(canopy_sample(w,h,seconds,x,y,tapped),program)
        draw(5,0,4)
        if mode==12:
            draw_dew(overlay,w,h,seconds,x,y,age)
            use(program);enable(position);vertex(position,2,0x1406,0,0,C.cast(quad,P))
        finish()
        assert error()==0
        pixels=(C.c_ubyte*(w*h*4))()
        read(0,0,w,h,0x1908,0x1401,pixels)
        return Image.frombytes('RGBA',(w,h),bytes(pixels)).transpose(Image.Transpose.FLIP_TOP_BOTTOM).convert('RGB')
    at_rest=render(width,height,0)
    assert at_rest.tobytes()==render(width,height,0).tobytes()
    assert at_rest.tobytes()!=render(width,height,0,.64,-.29).tobytes(),f'{mode} ignores tilt'
    sample_time=3.2
    for w,h,suffix in [(width,height,''),(height,width,'-landscape')]:
        frame=render(w,h,sample_time,storm=(240,1,.83,.69)) if mode==15 else render(w,h,sample_time)
        assert len(frame.getcolors(w*h) or [])>300,f'Blank scene {mode}{suffix}'
        assert frame.tobytes()!=render(w,h,8.3).tobytes(),f'{mode} ignores animation'
        frame.save(out/f'mode-{mode}{suffix}.png')
    if mode==19:
        # The visible flowers at these sizes use the fine mip levels. Dye the
        # coarser levels to expose a bad texture derivative at a cell boundary.
        views=((438,984,7.0,.53,-.3),(984,438,8.2,-1.5,1.5),(438,984,14.1,1.5,-1.5))
        clean=[render(*view).tobytes() for view in views]
        active_texture(0x84c0+4)
        bind_texture(0x0de1,textures[4])
        with Image.open(root/'app/src/main/res/drawable-nodpi/wildflower_sprigs.webp') as atlas:
            for level in range(7,max(atlas.size).bit_length()):
                tw,th=(max(1,length>>level) for length in atlas.size)
                marker=np.full((th,tw,4),(255,16,0,255),dtype=np.uint8)
                texture_image(0x0de1,level,0x1908,tw,th,0,0x1908,0x1401,P(marker.ctypes.data))
        for view,reference in zip(views,clean):
            assert render(*view).tobytes()==reference,'Coarse atlas pixels form seams across flowers'
        upload_texture(4,'wildflower_sprigs')
        # Isolate the actual visit pixels from wind and moving light at the same instant.
        times=(0,8,40,72)
        visitors=[np.asarray(render(438,984,second),dtype=np.int16) for second in times]
        upload_image(6,Image.new('RGBA',(4,2)))
        for second,scene in zip(times,visitors):
            diff=np.max(np.abs(scene-np.asarray(render(438,984,second))),axis=2)>9
            if second==0: assert not diff.any(),'Pollinators active when ambient motion is off'
            else: assert 25<diff.sum()<1800,'Field insect missing or out of scale'
        upload_texture(6,'wildflower_insects')
        # The oblique shafts cross the lower sky. It stays clear between sunbreaks. The occasional rays must reach it.
        def sky(second):return np.asarray(render(438,984,second),dtype=np.int16)[95:165]
        assert np.array_equal(sky(0),sky(39)) and np.abs(sky(0)-sky(14)).mean()>.4,'Sunbreak timing'
    if mode==18:
        def surface(seconds,x=0,taps=()):
            return np.asarray(render(width,height,seconds,x,.11*x,oil_taps=taps),dtype=np.int16)

        # Removing only the film leaves the real water optics and moving reflections exposed.
        full=[surface(second) for second in (0,24)]
        upload_image(4,Image.new('RGBA',(1,1),'black'))
        clear=[surface(second) for second in (0,24)]
        film=[np.abs(f-b).max(axis=2)>13 for f,b in zip(full,clear)]
        assert .2<film[0].mean()<.80,'Expose clear water between the drifting patches'
        assert (film[0]^film[1]).mean()>.035,'Oil edges must drift relative to the bed'
        assert np.abs(clear[0]-clear[1])[~(film[0]|film[1])].mean()>4,'The water must move independently'
        upload_texture(4,'oil_thickness')

        # The same clock isolates a tap from the ambient swell. A second wave
        # must leave the first intact outside the new disturbance.
        still=surface(6)
        yy,xx=np.mgrid[0:height,0:width]
        radius=np.hypot((xx+.5)/width-.48,(1-(yy+.5)/height-.45)*height*1.12/width)
        radii=[]
        for age in (.36,1.15):
            ring=surface(6,taps=[(.48,.45,age)])
            changed=np.abs(ring-still).max(axis=2)>6
            assert changed.sum()>500 and not changed[radius>.37*age+.20].any(),'Tap disturbance escaped the wavefront'
            radii.append(radius[changed].mean())
        assert radii[1]-radii[0]>.18,'Wavefront failed to travel'
        two=surface(6,taps=[(.48,.45,1.15),(.22,.81,.32)])
        assert np.abs(two-ring).sum()>2000 and np.array_equal(two[height//2:],ring[height//2:]),'Multiple ripples must coexist'
        assert np.array_equal(still,surface(6,taps=[(.48,.45,3.6)])),'Old touch wave persisted'

        # Count film that is completely surrounded by open water in the launch
        # area. Anything attached to the main slick reaches the crop boundary.
        from PIL import ImageDraw
        upload_image(3,Image.new('RGBA',(2,1),(164,164,164,255)))
        for w,h,region in ((width,height,(165,82,374,290)),(height,width,(665,365,847,498))):
            islands=[]
            for sec in (0,15,22,31):
                upload_texture(4,'oil_thickness')
                filmed=np.asarray(render(w,h,sec),dtype=np.int16)
                upload_image(4,Image.new('RGBA',(1,1),'black'))
                bare=np.asarray(render(w,h,sec),dtype=np.int16)
                mask=Image.fromarray((255*(np.abs(filmed-bare).max(2)>14)).astype(np.uint8)).crop(region)
                ImageDraw.Draw(mask).rectangle((0,0,mask.width-1,mask.height-1),outline=255)
                ImageDraw.floodfill(mask,(0,0),0)
                ys,xs=np.where(np.asarray(mask)>0)
                islands.append((len(xs),xs.mean() if len(xs) else 0))
            start,free,returning,merged=islands
            assert start[0]<30 and merged[0]<30,'Oil patch must reconnect to the parent film'
            assert min(free[0],returning[0])>350 and abs(free[1]-returning[1])>15,'Detached film must drift across open water'
        # Flat photographs and a uniform thickness remove every texture cue to tilt.
        upload_image(3,Image.new('RGBA',(2,1),(174,174,174,255)))
        for value in (0,143):
            upload_image(4,Image.new('RGBA',(1,1),(value,value,value,255)))
            shift=(surface(3,.69)-surface(3,-.69)).mean(axis=(0,1))
            if value==0:assert np.ptp(shift)<3,'Bare water acquired a false interference hue'
            else:assert np.ptp(shift)>30,'A fixed point on the film must shift hue with view angle'
    if mode==17:
        # Track the distant tower, middle slip face and near ripples under the same tilt.
        for w,h,patches in [(width,height,[(328,228),(236,361),(294,733)]),
                            (height,width,[(558,97),(466,181),(524,489)])]:
            steady=np.asarray(render(w,h,3.2),dtype=np.int16)
            tilted=np.asarray(render(w,h,3.2,.65),dtype=np.int16)
            shifts=[]
            for x,y in patches:
                patch=steady[y-8:y+8,x-9:x+9]
                shifts.append(min(range(-45,5),key=lambda dx:
                    np.abs(patch-tilted[y-8:y+8,x+dx-9:x+dx+9]).mean()))
            far,middle,near=shifts
            assert near<middle-6 and middle<far-6 and -6<far<=0,'Dune layers lost their depth'

        # The tuft is planted in the same coordinate system as the near ripples.
        # Preserve its lower-edge composition, but never demand independent motion.
        transparent=Image.new('RGBA',(1,1),(0,0,0,0))
        for angle in (-.55,0,.55):
            with_grass=np.asarray(render(width,height,4,angle),dtype=np.int16)
            upload_image(5,transparent)
            bare=np.asarray(render(width,height,4,angle),dtype=np.int16)
            ys,xs=np.where(np.abs(with_grass-bare).max(axis=2)>10)
            assert len(xs)>500 and ys.min()>.73*height,'Grass must frame the lower edge'
            upload_texture(5,'dune_grass')

        # Isolate a marker near the stems, and recover its sand-space coordinate
        # from the rendered pixels at two aspect ratios and on both tilt axes.
        from PIL import ImageDraw
        marker=Image.new('RGBA',(200,200))
        ImageDraw.Draw(marker).ellipse((152,176,160,184),fill='white')
        expected=np.array([.460+.260*.78,.085+.130*.10])
        for w,h in ((width,height),(440,height)):
            span=.90*np.array([w,h])/max(w,h)
            center=np.array([.518,.50])
            room=.5*span+.001
            for x,y in ((0,0),(-.55,-.55),(.55,.55),(-.55,.55),(.55,-.55)):
                upload_image(5,marker)
                planted=np.asarray(render(w,h,4,x,y),dtype=np.int16)
                upload_image(5,transparent)
                bare=np.asarray(render(w,h,4,x,y),dtype=np.int16)
                ys,xs=np.where(np.abs(planted-bare).max(axis=2)>10)
                assert len(xs)>12,'Root marker disappeared unexpectedly'
                uv=np.array([(xs.mean()+.5)/w,1-(ys.mean()+.5)/h])
                frame=center+(uv-.5)*span
                a=np.clip((frame[1]-.06)/(.44-.06),0,1)
                shift=np.clip(np.array([x,y])*(.043+.014*(1-a*a*(3-2*a))),
                              room-center,1-room-center)
                assert np.max(np.abs(frame+shift-expected))<.004,'Grass slipped relative to the sand'
        # The fixed root may be cropped out by a wide landscape framing. It must
        # not reappear at a different sand location just to follow a screen edge.
        upload_image(5,marker)
        planted=np.asarray(render(height,width,4),dtype=np.int16)
        upload_image(5,transparent)
        bare=np.asarray(render(height,width,4),dtype=np.int16)
        assert np.array_equal(planted,bare),'Offscreen root was moved into landscape framing'
        upload_texture(5,'dune_grass')

        gold=np.asarray(render(width,height,0),dtype=np.int16)
        blue=np.asarray(render(width,height,300),dtype=np.int16)
        sand_gold=gold[710:900,40:240].mean(axis=(0,1))
        sand_blue=blue[710:900,40:240].mean(axis=(0,1))
        assert sand_gold[0]>2*sand_gold[2] and sand_blue[2]>sand_blue[0],'Five minutes must carry sand into blue hour'

        crossing=np.asarray(render(width,height,15),dtype=np.int16)
        upload_image(7,Image.new('RGBA',(1,1),(0,0,0,0)))
        without_beetle=np.asarray(render(width,height,15),dtype=np.int16)
        ys,xs=np.where(np.abs(crossing-without_beetle).max(axis=2)>8)
        assert len(xs)>30 and ys.min()>.65*height and np.ptp(xs)<.05*width,'Beetle lost its foreground scale'

        # A plain sand surface exposes the foot depressions and isolates the crest spray.
        upload_image(3,Image.new('RGBA',(1,1),(180,120,70,255)))
        footsteps=np.asarray(render(width,height,15,dusk=0),dtype=np.int16)[590:840,215:235,0]
        filled_in=np.asarray(render(width,height,55,dusk=0),dtype=np.int16)[590:840,215:235,0]
        assert (filled_in-footsteps>8).sum()>6,'Tracks must fade after the beetle passes'
        upload_image(6,Image.new('RGBA',(1,1),(42,54,66,255)))
        for angle in (-.9,.9):
            frame=np.asarray(render(width,height,7,angle,dusk=0),dtype=np.int16)
            crest=round(width/2+(.505-.518-angle*.020)*height/.9)
            sunlit=frame[240:345,:,0]-frame[240:345,:,2]>10
            left=sunlit[:,crest-145:crest-25].sum()
            right=sunlit[:,crest+25:crest+145].sum()
            upwind,downwind=(right,left) if angle<0 else (left,right)
            assert downwind>4*max(1,upwind) and downwind>600,'Summit plume must follow the wind'
        left=np.asarray(render(width,height,7,-.65,dusk=0))
        right=np.asarray(render(width,height,7,.65,dusk=0))
        assert np.median(right[755:815,80:230,0])>np.median(left[755:815,80:230,0])+3,'Ripple highlights ignore view angle'
        early=np.asarray(render(width,height,0),dtype=np.int16)
        later=np.asarray(render(width,height,18,dusk=0),dtype=np.int16)
        changed=np.abs(early-later).max(axis=2)>4
        assert changed[:150].mean()>.07 and changed[325:455].mean()>.05,'Cirrus and crest spray must move at rest'
        upload_image(6,Image.new('RGBA',(1,1),'white'))
        bird=np.asarray(render(width,height,25,dusk=0))[:155,:,0]<185
        empty_sky=np.asarray(render(width,height,72,dusk=0))[:155,:,0]<185
        assert 8<bird.sum()<180 and not empty_sky.any(),'The solitary bird must glide through and leave the sky'
    if mode==11:
        data=rain_sample(width,height,3.2,0,0)
        with_film=np.asarray(render(width,height,3.2))
        tapped=np.asarray(render(width,height,3.2,age=.32))
        assert np.array_equal(tapped,with_film),'A tap disturbed the rain on the glass'
        cols,rows,fw,fh=struct.unpack_from('>4i',data)
        upload_rain(data[:-fw*fh]+bytes(fw*fh),program)
        draw(5,0,4);finish()
        pixels=(C.c_ubyte*(width*height*4))()
        read(0,0,width,height,0x1908,0x1401,pixels)
        dry=np.frombuffer(pixels,dtype=np.uint8).reshape(height,width,4)[::-1,:,:3]
        changed=(np.abs(dry.astype(int)-with_film)>8).any(axis=2)
        assert changed[:height*3//4].sum()>160,'Deposited water film is invisible'
    if mode==12:
        dry=np.asarray(render(width,height,3.2))
        shaken=np.asarray(render(width,height,3.2,age=.32))
        changed=(np.abs(dry.astype(int)-shaken)>12).any(axis=2)
        assert changed.sum()>45,'Tapping the web did not dislodge visible dew'
    if mode==13:
        resting=np.asarray(render(width,height,2.1))
        lifted=np.asarray(render(width,height,2.1,tapped=True))
        changed=(np.abs(lifted.astype(int)-resting)>12).any(axis=2)
        assert changed.sum()>180,'Tapped canopy leaf did not move in the rendered frame'
        assert not changed[:height//2].any(),'Tapping the nearest leaf displaced another layer'
        # Use the photographed alpha against the same animated scene to locate the
        # crown at the floor. Exercise tall gesture, shorter button and landscape viewports.
        fern=Image.open(root/'app/src/main/res/drawable-nodpi/canopy_fern.webp').convert('RGBA')
        matte=Image.new('RGBA',fern.size,'white')
        matte.putalpha(fern.getchannel('A'))
        for w,h in ((420,944),(420,880),(944,420)):
            roots,tips=[],[]
            for tilt in (-1.4,1.4):
                upload_image(5,matte)
                planted=np.asarray(render(w,h,3.2,tilt,tilt),dtype=np.int16)
                upload_image(5,Image.new('RGBA',(1,1),(0,0,0,0)))
                bare=np.asarray(render(w,h,3.2,tilt,tilt),dtype=np.int16)
                mask=(planted-bare).max(2)>45
                roots.append(mask[-1])
                tips.append(np.where(mask)[0].min())
            assert roots[0].sum()>12 and np.count_nonzero(roots[0]^roots[1])<5,'Fern base lifted or slid along the floor'
            assert abs(tips[0]-tips[1])>15,'Fern fronds stopped responding to tilt'
    if mode==14:
        # Pin the mechanism. A change to civil time must still place each hand on its index.
        dial_x=int(width*(.5-.180))
        dial_y=int(height*(.5-.024)-width*.236)
        for earlier,later,radius in [(3*3600,9*3600,.098),(15*60,45*60,.156),(15,45,.186)]:
            right=np.asarray(render(width,height,0,local_time=earlier)).astype(int)
            left=np.asarray(render(width,height,0,local_time=later)).astype(int)
            for side in (-1,1):
                px=dial_x+round(side*width*radius*1.18)
                change=np.abs(right[dial_y-3:dial_y+4,px-3:px+4]-left[dial_y-3:dial_y+4,px-3:px+4])
                assert change.max()>80,'Watch hand missed its expected index'
            assert np.array_equal(right[:,:20],left[:,:20]),'Wall time displaced the movement'
        # Hold tilt and animation fixed. Only the dial and hide respond to civil time.
        strap=(slice(0,32),slice(width//2-30,width//2+30))
        def band_at(sec):
            return np.asarray(render(width,height,0,local_time=sec))[strap]
        shades=[band_at(q*900+6) for q in range(6)]
        for q,shade in enumerate(shades):
            assert np.array_equal(shade,band_at(q*900+899)),'Leather color drifted inside a quarter'
            assert np.array_equal(shade,band_at((q+1)*900)),'Dye jumped at the quarter boundary'
            for other in shades[:q]:
                assert abs(shade.astype(float)-other).mean()>5,'Leather dyes are indistinguishable'
        assert np.array_equal(band_at(43199),band_at(0)),'Leather color jumped at twelve'
        assert not np.array_equal(band_at(900+3),shades[1]),'Quarter-hour transition is missing'
        before=np.asarray(render(width,height,0,local_time=902.0))
        after=np.asarray(render(width,height,0,local_time=902.5))
        assert not np.array_equal(before[strap],after[strap]),'Dye transition steps only once per second'
        area=(slice(dial_y-55,dial_y+55),slice(dial_x-55,dial_x+55))
        assert np.array_equal(before[area],after[area]),'Second hand moved between ticks'
    if mode==16:
        still=np.asarray(render(width,height,3.2),dtype=np.int16)
        u2(loc('touchPoint'),.52,.19)
        tapped=np.asarray(render(width,height,3.2,age=.32),dtype=np.int16)
        water_patch=np.abs(tapped-still)[int(height*.75):int(height*.85),int(width*.42):int(width*.64)]
        assert (water_patch.max(axis=2)>3).sum()>100,'Tap missed the bayou water'
        assert np.array_equal(still[:height//4],tapped[:height//4]),'Tap disturbed the canopy'

        # Isolate the fireflies from the new water response. A nearby tap must move a whole lantern.
        clear=Image.new('RGBA',(1,1),(0,0,0,0))
        upload_image(3,Image.new('RGBA',(1,1),'black'))
        upload_image(6,clear)
        upload_image(7,clear)
        lights=np.asarray(render(width,height,3.2),dtype=np.int16)
        region=lights[height//3:height//2,width//6:width*5//6,1]
        py,px=np.unravel_index(np.argmax(region),region.shape)
        y,x=py+height//3,px+width//6
        assert lights[y,x,1]>95,'No bright firefly over the far bank'
        u2(loc('touchPoint'),x/width+.035,1-y/height)
        evading=np.asarray(render(width,height,3.2,age=.20),dtype=np.int16)
        assert lights[y,x,1]-evading[y,x,1]>45,'Firefly stayed at its original position'
        nearby=evading[y-35:y+36,x-35:x+36,1]
        assert nearby.max()>lights[y,x,1]*.66,'Firefly disappeared when scattered'

        # The frog breathes while its perch stays still in the camera frame.
        upload_texture(7,'bayou_frog')
        inhale=np.asarray(render(width,height,.58),dtype=np.int16)
        exhale=np.asarray(render(width,height,1.86),dtype=np.int16)
        movement=np.abs(inhale-exhale).max(axis=2)
        throat=movement[int(height*.75):int(height*.78),int(width*.66):int(width*.75)]
        assert (throat>3).sum()>15,'Treefrog throat did not breathe'
        branch=movement[int(height*.77):int(height*.80),int(width*.88):int(width*.96)]
        assert np.percentile(branch,95)<=1,'Breathing displaced the supporting branch'
    if mode==15:
        quiet=np.asarray(render(width,height,5)).astype(int)
        patterns=[]
        for key in (240,765,1026):
            lit=np.asarray(render(width,height,5,storm=(key,1,0,.85))).astype(int)
            bolt=np.asarray(render(width,height,5,storm=(key,1,1,.85))).astype(int)
            dark=(quiet.mean(axis=2)<85)
            lift=(lit-quiet).mean(axis=2)
            if key==240:
                region=dark & (np.arange(height)[:,None]>height*.65)
                assert (lift[region]>24).sum()>width*4,'Lower dark cloud bank missed the flash'
            core=(bolt-lit).max(axis=2)>42
            assert core.sum()>width//2,'Lightning channel is missing'
            assert not any(np.array_equal(core,old) for old in patterns),'Strike path repeated'
            patterns.append(core)
        # A buried discharge casts a broad pool of light above and within the shelf.
        quiet_sheet=np.asarray(render(width,height,75),dtype=np.int16)
        sheet=np.asarray(render(width,height,75,storm=(3,1,0,.85),route=(.19,.47,.88,.39)),dtype=np.int16)
        lift=(sheet-quiet_sheet).mean(axis=2)
        center=slice(width//4,width*3//4)
        assert np.median(lift[int(.29*height):int(.35*height),center])>40,'Upper billows missed the sheet flash'
        assert np.median(lift[int(.57*height):int(.64*height),center])>60,'Dark shelf missed the sheet flash'
        assert lift[-height//50:].max()<5,'Cloud flash washed out the ridge'
        # A vertical discharge disappears inside the front shelf and returns below it.
        route=(.48,.91,.48,.08)
        lit=np.asarray(render(width,height,5,storm=(240,1,0,.85),route=route)).astype(int)
        bolt=np.asarray(render(width,height,5,storm=(240,1,1,.85),route=route)).astype(int)
        channel=(bolt-lit).max(axis=2)>42
        assert channel[int(height*.16):int(height*.46)].any()
        assert not channel[int(height*.57):int(height*.62)].any(),'Shelf did not hide the channel'
        assert channel[int(height*.74):int(height*.86)].any()
        assert not channel[-int(height*.045):].any(),'Bolt leaked onto the hills'
        # Track recognizable cloud features in the composed frames, allowing for the shelf's curl.
        for w,h,shelf_row in [(width,height,.60),(height,width,.44)]:
            before=np.asarray(render(w,h,5).convert('L'),dtype=np.int16)
            after=np.asarray(render(w,h,9).convert('L'),dtype=np.int16)
            tilted=np.asarray(render(w,h,5,.4,0).convert('L'),dtype=np.int16)
            def travel(frame,row,column=.5):
                y,x=round(h*row),round(w*column)
                patch=before[y-9:y+9,x-16:x+16]
                candidates=((np.abs(patch-frame[y+dy-9:y+dy+9,x+dx-16:x+dx+16]).mean(),dx)
                            for dx in range(-24,25) for dy in range(-12,13))
                return min(candidates)[1]
            high,low=travel(after,.18),travel(after,shelf_row)
            assert high < -3 and low > abs(high), 'Expected slow leftward towers and a faster rightward shelf'
            assert travel(after,.08,.92)>8,'Upper-right cloud missed the shelf wind'
            assert travel(tilted,.08,.92)<travel(tilted,.18)-6,'Overhead cloud lacks foreground parallax'
            assert travel(after,.89,.56)>6,'Valley mist did not move along the ridge'
            assert np.array_equal(before[-h//40:],after[-h//40:]),'Cloud motion dragged the ridgeline'
        # Remove only the photographic wisps to verify their depth and vertical extent.
        upload_image(4,Image.new('RGBA',(1,1),(0,0,0,0)))
        clear=np.asarray(render(width,height,5),dtype=np.int16)
        fog_change=np.abs(quiet-clear).max(axis=2)
        assert np.percentile(fog_change[int(.84*height):int(.93*height)],75)>9,'Near fog is invisible'
        assert not fog_change[:height//2].any(),'Ground fog has spread across the sky'
        assert not fog_change[-height//40:].any(),'Ground fog erased the foreground hills'
        # View the actual moving shelf mask in isolation as the texture join crosses the screen.
        painted=Image.open(root/'app/src/main/res/drawable-nodpi/nature_storm.webp')
        white=Image.new('RGBA',painted.size,'white')
        white.putalpha(painted.getchannel('A'))
        upload_image(3,white)
        upload_image(6,Image.new('RGBA',(1,1),'black'))
        upload_image(7,Image.new('RGBA',(1,1),(0,0,0,0)))
        w,h=height,width
        band=np.asarray(render(w,h,75).convert('L'))[:int(h*.60)]>120
        assert band.any(axis=0).all(),'Shelf broke apart at the texture join'
        lip=band.argmax(axis=0)
        step=w//16
        assert np.max(np.abs(lip[step:]-lip[:-step]))<.6*step,'Shelf pinched into a steep fold'


for new_mode,texture_name in enumerate(('forest','garden','canopy','plate','storm','meadow','dunes','oil','wildflowers'),11):
    check_nature(new_mode,texture_name)
print('All nine nature scenes rendered in portrait and landscape; tilt, ambient, touch and lightning checks passed.')
