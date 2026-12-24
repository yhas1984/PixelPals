#include <source_location>
#include <png.h>
#include <webp/encode.h>
#include <webp/decode.h>
#include <algorithm>
#include <cmath>
#include <filesystem>
#include <fstream>
#include <iostream>
#include <stdexcept>
#include <string>
#include <vector>

using namespace std;
namespace fs = std::filesystem;
using Bytes = vector<uint8_t>;
void require(bool ok, source_location s=source_location::current()) { if (!ok) throw runtime_error("invalid sprite data at line "+to_string(s.line())); }

struct Raster {
    int w,h;
    Bytes data;
    Raster(int width,int height): w(width), h(height), data(w*h*4) {}
    Raster(fs::path p) {
        png_image in{};
        in.version=PNG_IMAGE_VERSION;
        require(png_image_begin_read_from_file(&in,p.c_str()));
        in.format=PNG_FORMAT_RGBA;
        w=in.width; h=in.height;
        data.resize(PNG_IMAGE_SIZE(in));
        require(png_image_finish_read(&in,nullptr,data.data(),0,nullptr));
        png_image_free(&in);
    }
    void save(fs::path p) const {
        png_image out{};
        out.version=PNG_IMAGE_VERSION;
        out.width=w; out.height=h; out.format=PNG_FORMAT_RGBA;
        require(png_image_write_to_file(&out,p.c_str(),0,data.data(),0,nullptr));
    }
    uint8_t* at(int x,int y) { return &data[4*(y*w+x)]; }
    Raster region(int x,int y,int width,int height) {
        require(x>=0 && y>=0 && x+width<=w && y+height<=h);
        Raster r(width,height);
        for (int i=0;i<height;++i) copy_n(at(x,y+i),4*width,r.at(0,i));
        return r;
    }
};

void encode(const Raster &r, const string &mode, fs::path file) {
    WebPConfig c;
    require(WebPConfigInit(&c));
    c.lossless=mode=="lossless";
    c.quality=c.lossless?85:stoi(mode);
    c.method=5;
    c.use_sharp_yuv=1;
    c.alpha_quality=100;
    require(WebPValidateConfig(&c));
    WebPPicture pic;
    require(WebPPictureInit(&pic));
    pic.width=r.w; pic.height=r.h; pic.use_argb=1;
    WebPMemoryWriter buf;
    WebPMemoryWriterInit(&buf);
    pic.writer=WebPMemoryWrite;
    pic.custom_ptr=&buf;
    require(WebPPictureImportRGBA(&pic,r.data.data(),4*r.w));
    require(WebPEncode(&c,&pic));
    WebPPictureFree(&pic);
    int w,h;
    auto decoded=WebPDecodeRGBA(buf.mem,buf.size,&w,&h);
    require(decoded && w==r.w && h==r.h);
    unsigned long long error=0, count=0;
    for (size_t j=0;j<r.data.size();j+=4) {
        const int a=r.data[j+3];
        require(a==decoded[j+3]);
        if (!a) continue;
        for (int k=0;k<3;++k) {
            const int d=((r.data[j+k]-decoded[j+k])*a)/255;
            error+=d*d;
            count++;
        }
    }
    require(mode!="lossless" || error==0);
    WebPFree(decoded);
    ofstream output(file,ios::binary);
    output.write(reinterpret_cast<char*>(buf.mem),buf.size);
    require(output.good());
    cout<<","<<buf.size<<","<<error<<","<<count;
    WebPMemoryWriterClear(&buf);
}

int main(int argc,char **argv) {
    require(argc==3);
    const fs::path src=argv[1], out=argv[2];
    const vector<string> formats={"lossless","95","90","85"};
    cout<<"stage,key,left,top,width,height,ground";
    for(auto &mode:formats) {
        fs::create_directories(out/mode);
        cout<<",b"<<mode<<",sse"<<mode<<",n"<<mode;
    }
    cout<<endl;
    fs::create_directories(out/"ref");
    for (string age:{"bebe","adulta"}) {
        const bool baby=age=="bebe";
        for (string group:{"movimiento","giro","cuidados","retrato"}) {
            const bool care=group=="cuidados", turn=group=="giro", thumb=group=="retrato";
            if (turn && !baby) continue;
            const int side=thumb?128:care?256:384;
            Raster atlas(thumb?out/(age+"-portrait.png"):src/(age+"-"+group+".png"));
            const int count=thumb?1:care?24:turn?2:baby?19:24;
            const int cols=thumb?1:turn?2:4;
            require(atlas.w==cols*side && atlas.h==((count+cols-1)/cols)*side);
            for (int n=0;n<count;++n) {
                const int id=turn?n+22:n;
                string key=(thumb?"P":care?"C":turn?"T":"M")+to_string(id);
                const string stem=age+"-"+key;
                auto cell=atlas.region(n%cols*side,n/cols*side,side,side);
                if (!care && id==23) {
                    Raster front(out/(age+"-front.png"));
                    // Register the frontal stance on the nose axis and the lowest sole.
                    int bottom=0;
                    for(int y=0;y<front.h;y++) for(int x=0;x<front.w;x++)
                        if (front.at(x,y)[3]>38) bottom=y+1;
                    const int dx=192-round((baby?429.:438.)*front.w/887.);
                    const int dy=368-bottom;
                    fill(cell.data.begin(),cell.data.end(),0);
                    for(int y=0;y<front.h;y++) for(int x=0;x<front.w;x++) {
                        if (front.at(x,y)[3]<=8) continue;
                        if(x+dx<4 || y+dy<4 || x+dx>=380 || y+dy>=380) {
                            require(front.at(x,y)[3]<=38);
                            continue;
                        }
                        copy_n(front.at(x,y),4,cell.at(x+dx,y+dy));
                    }
                }
                int l=side,t=side,r=0,b=0,ground=0;
                for(int y=0;y<side;y++) for(int x=0;x<side;x++) {
                    auto p=cell.at(x,y);
                    if (p[3]<=8) {fill_n(p,4,0); continue;}
                    l=min(l,x); r=max(r,x+1); t=min(t,y); b=max(b,y+1);
                    if (p[3]>38) ground=y+1;
                }
                require(ground>0);
                if (!thumb) {
                    require(min({l,t,side-r,side-b})>=4);
                    require(ground==(care?238:id==12?(baby?323:301):368));
                }
                // Two clear texels around the content for bilinear sampling.
                l=max(0,l-2); t=max(0,t-2); r=min(side,r+2); b=min(side,b+2);
                if (thumb) { l=t=0; r=b=side; }
                cell.save(out/"ref"/(stem+".png"));
                auto crop=cell.region(l,t,r-l,b-t);
                cout<<age<<","<<key<<","<<l<<","<<t<<","<<crop.w<<","<<crop.h<<","<<ground;
                for(auto &mode:formats) encode(crop,mode,out/mode/(stem+".webp"));
                cout<<endl;
            }
        }
    }
}
