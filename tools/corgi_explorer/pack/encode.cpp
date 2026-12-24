// Offline sprite compiler. Inputs are never overwritten.
#include <webp/encode.h>
#include <webp/decode.h>
#include <png.h>
#include <algorithm>
#include <array>
#include <filesystem>
#include <fstream>
#include <iostream>
#include <stdexcept>
#include <vector>
#include <cmath>

namespace fs = std::filesystem;
using namespace std;
struct Pixel {
    uint8_t r,g,b,a;
    bool operator==(const Pixel&) const = default;
};
static_assert(sizeof(Pixel)==4);
using Raster = vector<Pixel>;
constexpr int W=1024, H=1536, S=256;
void expect(bool ok,string detail) { if(!ok) throw runtime_error(detail); }
Raster load(fs::path file,int w=W,int h=H) {
    png_image p{}; p.version = PNG_IMAGE_VERSION;
    expect(png_image_begin_read_from_file(&p,file.c_str()),file.string());
    expect(p.width==unsigned(w) && p.height==unsigned(h),"geometry "+file.string());
    p.format=PNG_FORMAT_RGBA;
    Raster data(w*h);
    expect(png_image_finish_read(&p,nullptr,data.data(),0,nullptr),"decode PNG");
    png_image_free(&p);
    return data;
}
void png(fs::path file,const Raster& data) {
    png_image p{}; p.version=PNG_IMAGE_VERSION; p.width=W; p.height=H; p.format=PNG_FORMAT_RGBA;
    expect(png_image_write_to_file(&p,file.c_str(),false,data.data(),0,nullptr),"write PNG");
}
Raster webp(fs::path file,const Raster& data,int w,int h) {
    expect(int(data.size())==w*h,"raster length");
    WebPConfig c;
    expect(WebPConfigInit(&c),"webp config");
    c.lossless=1; c.quality=100; c.method=6; c.exact=1;
    WebPPicture pic;
    expect(WebPPictureInit(&pic),"webp init");
    pic.use_argb=1; pic.width=w; pic.height=h;
    expect(WebPPictureImportRGBA(&pic,(const uint8_t*)data.data(),4*w),"webp import");
    WebPMemoryWriter buffer; WebPMemoryWriterInit(&buffer);
    pic.writer=WebPMemoryWrite; pic.custom_ptr=&buffer;
    expect(WebPEncode(&c,&pic),"webp encode");
    WebPPictureFree(&pic);
    ofstream dest(file,ios::binary);
    dest.write((char*)buffer.mem,buffer.size); dest.close();
    expect(dest.good(),"file write");
    Raster decoded(w*h);
    expect(WebPDecodeRGBAInto(buffer.mem,buffer.size,(uint8_t*)decoded.data(),4*w*h,4*w),"webp decode");
    WebPMemoryWriterClear(&buffer);
    expect(decoded==data,"lossless mismatch");
    return decoded;
}
int pos(int cell,int x,int y) { return ((cell/4)*S+y)*W+(cell%4)*S+x; }

// Pick the connected body which overlaps the approved guide. Never resample the character.
void cleanC13(Raster& sheet,const Raster& guide) {
    vector<int> seen(S*S);
    int removed=0, components=0, bodies=0;
    for(int i=0;i<S*S;i++) {
        if(seen[i] || !sheet[pos(13,i%S,i/S)].a) continue;
        vector<int> queue{i}; seen[i]=1;
        int overlap=0;
        for(size_t j=0;j<queue.size();++j) {
            int x=queue[j]%S,y=queue[j]/S;
            if(guide[((2*y+1)*1254/512)*1254+(2*x+1)*1254/512].a>128) overlap++;
            for(int dy=-1;dy<=1;++dy) for(int dx=-1;dx<=1;++dx) {
                int u=x+dx,v=y+dy,k=v*S+u;
                if(u<0 || u>=S || v<0 || v>=S || seen[k] || !sheet[pos(13,u,v)].a) continue;
                seen[k]=1; queue.push_back(k);
            }
        }
        if(overlap>15000) { ++bodies; continue; }
        expect(queue.size()<=35,"unexpected C13 component");
        ++components;
        for(int k:queue) { sheet[pos(13,k%S,k/S)]={}; ++removed; }
    }
    expect(bodies==1 && removed==267 && components==104,"unexpected C13 revision");
    // The white spur touches the back, so it survives a connected-component pass.
    int attached=0;
    for(int y=131;y<=134;y++) for(int x=82;x<=86;x++) {
        auto& p=sheet[pos(13,x,y)];
        if(p.a>240 && p.r>190 && p.g>180 && p.b>170) { p={}; ++attached; }
    }
    expect(attached==9,"unexpected C13 seam");
}

// The four gaps have a dark ink boundary. Grow from a background seed in the
// reference, stopping at that boundary rather than treating white paws as matte.
void clearGaps(Raster& sheet,const Raster& guide) {
    const array<int,4> cells={2,3,12,14};
    for(int j=0;j<4;j++) {
        int cell=cells[j], x0=(j%2)*627, y0=(j/2)*627;
        int clear=0;
        for(int y=215;y<233;y++) for(int x=145;x<160;x++)
            if(guide[(y0+y*627/S)*1254+x0+x*627/S].a<12) ++clear;
        expect(clear>20,"guide has no paw gap");
        vector<pair<int,int>> seeds{{151,219}};
        int removed=0;
        while(!seeds.empty()) {
            auto [x,y]=seeds.back(); seeds.pop_back();
            if(x<141 || x>161 || y<211 || y>233) continue;
            // C2 has a pale highlight in the ink separating the nearer paw.
            if(cell==2 && x<(y<=218 ? 147 : 146)) continue;
            auto& p=sheet[pos(cell,x,y)];
            if(!p.a || p.r<95 || int(p.r)-p.b>45) continue;
            p={}; ++removed;
            for(int u=x-1;u<=x+1;u++) for(int v=y-1;v<=y+1;v++) seeds.emplace_back(u,v);
        }
        cout<<"C"<<cell<<" gap "<<removed<<endl;
        expect(removed>=45 && removed<=150,"unexpected paw gap");
    }
}
// One approved pocket per movement family, registered to the brass stud.
// Blend only the perimeter into the fabric. Keep the armhole, paws and outer alpha.
struct Anchor { int x,y; };
void stabilize(Raster& sheet,int first,array<Anchor,4> anchors,int rx,int ry) {
    auto from=anchors[0];
    for(int j=1;j<4;j++) {
        auto to=anchors[j];
        for(int y=-ry;y<=ry;y++) for(int x=-rx;x<=rx;x++) {
            double k=clamp(min(rx-abs(x),ry-abs(y)) / 3.,0.,1.);
            if(first==12 && j==1 && to.x==84) k=min(k,clamp((x+12)/3.,0.,1.));
            auto a=sheet[pos(first,from.x+x,from.y+y)];
            auto& b=sheet[pos(first+j,to.x+x,to.y+y)];
            if(a.a<240 || b.a<240 || k==0) continue;
            auto blend=[k](int src,int dst){return uint8_t(round(k*src+(1-k)*dst));};
            b={blend(a.r,b.r),blend(a.g,b.g),blend(a.b,b.b),b.a};
        }
        for(int y=-6;y<=6;y++) for(int x=-8;x<=8;x++)
            { auto a=sheet[pos(first,from.x+x,from.y+y)], b=sheet[pos(first+j,to.x+x,to.y+y)];
              expect(a.r==b.r && a.g==b.g && a.b==b.b,"pocket drift "+to_string(first+j)); }
    }
}
void registerPockets(Raster& sheet,bool baby,bool motion) {
    if(motion && baby) stabilize(sheet,10,{{{96,187},{89,182},{95,186},{91,183}}},20,18);
    if(motion && !baby) stabilize(sheet,10,{{{100,170},{101,167},{103,170},{108,166}}},18,18);
    if(motion) return;
    if(baby) {
        stabilize(sheet,8,{{{97,184},{93,184},{94,182},{97,184}}},16,12);
        stabilize(sheet,12,{{{104,181},{101,181},{90,175},{101,182}}},16,13);
        stabilize(sheet,20,{{{105,182},{104,181},{107,179},{105,182}}},16,13);
    } else {
        stabilize(sheet,8,{{{93,166},{93,165},{98,165},{95,164}}},16,14);
        stabilize(sheet,12,{{{95,170},{84,169},{94,170},{94,169}}},15,14);
        stabilize(sheet,20,{{{96,172},{97,172},{97,172},{96,171}}},15,14);
    }
}

// Opaque and translucent replacements use the original coordinates. An alpha
// value of 1 in the patch is reserved for clearing a pixel, never for blending.
void delta(fs::path folder,string id,const Raster& base,const Raster& target) {
    Raster output=base;
    for(int row=0;row<6;row++) {
        Raster strip(W*S);
        for(int j=0;j<W*S;j++) {
            int i=row*S*W+j;
            if(base[i]==target[i]) continue;
            expect(target[i].a>1 || target[i]==Pixel{},"invalid transparency marker");
            strip[j]=target[i].a ? target[i] : Pixel{0,0,0,1};
        }
        auto part=webp(folder/(id+"-"+to_string(row)+".webp"),strip,W,S);
        for(int j=0;j<W*S;j++) {
            if(part[j].a) output[row*S*W+j]=part[j].a==1 ? Pixel{} : part[j];
        }
    }
    expect(output==target,"delta mismatch");
}
Raster thumbnail(const Raster& master) {
    WebPPicture pic;
    expect(WebPPictureInit(&pic),"icon init");
    pic.use_argb=1; pic.width=S; pic.height=S;
    expect(WebPPictureImportRGBA(&pic,(const uint8_t*)master.data(),W*4),"icon import");
    expect(WebPPictureRescale(&pic,128,128),"icon resize");
    Raster icon(128*128);
    for(int i=0;i<128*128;++i) {
        uint32_t v=pic.argb[(i/128)*pic.argb_stride+i%128];
        icon[i]={uint8_t(v>>16),uint8_t(v>>8),uint8_t(v),uint8_t(v>>24)};
    }
    WebPPictureFree(&pic);
    return icon;
}
int main(int argc,char** argv) {
    expect(argc==4,"usage: encode age bank output");
    string age=argv[1],bank=argv[2],id=age+"-"+bank;
    const bool baby=age=="bebe",motion=bank=="corgi_motion_v2";
    expect((baby || age=="adulto") && (motion || bank=="care_v1" || bank=="evolution"),"invalid bank");
    fs::path out=argv[3], docs="docs/companion/corgi-explorador";
    if (bank=="evolution") {
        // Package the intact 512px M0 cell from the art study, without resampling the motion atlas.
        const auto study=load(docs/("explorador-"+age+".png"),1536,1024);
        uint8_t* bytes=nullptr;
        const auto count=WebPEncodeRGBA(reinterpret_cast<const uint8_t*>(study.data()),512,512,1536*4,96,&bytes);
        expect(count>0,"evolution webp");
        ofstream file(out/(baby?"baby.webp":"adult.webp"),ios::binary);
        file.write(reinterpret_cast<const char*>(bytes),count);
        WebPFree(bytes);
        expect(file.good(),"write evolution");
        return 0;
    }
    auto file=bank+".png";
    const auto base=load(fs::path(baby?"app/src/main/assets/pets/corgi/baby":"app/src/carePreview/assets/pets/corgi")/file);
    auto master=load(docs/"fase3"/(id+".png"));
    for(size_t i=0;i<master.size();++i) {
        expect(master[i].a==base[i].a,"original alpha");
        // Undo the Android PNG round trip in untouched antialiased boundary pixels.
        if(base[i].a<220) master[i]=base[i];
    }
    if(!motion && !baby) {
        cleanC13(master,load(docs/"fase4/guia-c13.png",1254,1254));
        clearGaps(master,load(docs/"fase4/guia-patas.png",1254,1254));
    }
    registerPockets(master,baby,motion);
    png(out/"masters"/(id+".png"),master);
    if(motion) {
        webp(out/"A"/(age+".webp"),thumbnail(master),128,128);
        fs::copy_file(out/"A"/(age+".webp"),out/"B"/(age+".webp"),fs::copy_options::overwrite_existing);
    }
    auto reference=webp(out/"A"/(id+".webp"),master,W,H);
    delta(out/"B",id,base,reference);
    cout<<id<<" OK"<<endl;
}
