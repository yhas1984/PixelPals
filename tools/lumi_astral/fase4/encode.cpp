#include <png.h>
#include <webp/encode.h>
#include <webp/decode.h>
#include <algorithm>
#include <array>
#include <filesystem>
#include <fstream>
#include <iostream>
#include <stdexcept>
#include <vector>
using namespace std;
namespace fs = std::filesystem;

// Independent texture, two transparent pixels for bilinear sampling, original cell coordinates.
void check(bool valid) { if (!valid) throw runtime_error("invalid cell or encoding"); }
int main(int argc, char **argv) {
    check(argc==4);
    fs::path dir=argv[1];
    string name=argv[2];
    int side=stoi(argv[3]);
    png_image img{};
    img.version=PNG_IMAGE_VERSION;
    check(png_image_begin_read_from_file(&img,(dir/"ref"/(name+".png")).c_str()));
    img.format=PNG_FORMAT_RGBA;
    check(int(img.width)==side && int(img.height)==side);
    vector<uint8_t> data(PNG_IMAGE_SIZE(img));
    check(png_image_finish_read(&img,nullptr,data.data(),0,nullptr));
    png_image_free(&img);
    int l=side,r=0,t=side,b=0,ground=0;
    for (int i=0;i<side*side;i++) {
        int a=data[4*i+3], x=i%side, y=i/side;
        if(!a) continue;
        if(a>38) ground=y+1;
        l=min(l,x);r=max(r,x+1);t=min(t,y);b=max(b,y+1);
    }
    check(ground>0 && min({l,t,side-r,side-b})>=2);
    l-=2; t-=2; r+=2; b+=2;
    if(side==128) {l=t=0;r=b=128;}
    int w=r-l,h=b-t;
    cout<<name<<","<<side<<","<<l<<","<<t<<","<<w<<","<<h<<","<<ground;
    for(int q:{0,95,90,85}) {
        WebPConfig conf;
        check(WebPConfigInit(&conf));
        conf.lossless=q==0; conf.method=5; conf.quality=q?q:85;
        conf.alpha_quality=100; conf.use_sharp_yuv=1;
        check(WebPValidateConfig(&conf));
        WebPPicture pic;
        check(WebPPictureInit(&pic));
        pic.width=w; pic.height=h; pic.use_argb=1;
        WebPMemoryWriter buf;
        WebPMemoryWriterInit(&buf);
        pic.writer=WebPMemoryWrite;
        pic.custom_ptr=&buf;
        check(WebPPictureImportRGBA(&pic,data.data()+4*(t*side+l),side*4));
        check(WebPEncode(&conf,&pic));
        WebPPictureFree(&pic);
        int dw,dh;
        auto raw=WebPDecodeRGBA(buf.mem,buf.size,&dw,&dh);
        check(raw && dw==w && dh==h);
        long long sse=0,count=0;
        for(int i=0;i<w*h;i++) {
            auto p=&data[4*((i/w+t)*side+i%w+l)];
            int a=p[3];
            check(a==raw[4*i+3]);
            if(!a) continue;
            for(int j=0;j<3;j++) {
                int d=(p[j]-raw[4*i+j])*a/255;
                sse+=d*d;
                count++;
            }
        }
        check(q||sse==0);
        WebPFree(raw);
        ofstream out(dir/to_string(q)/(name+".webp"),ios::binary);
        out.write(reinterpret_cast<char*>(buf.mem),buf.size);
        check(out.good());
        cout<<","<<buf.size<<","<<sse<<","<<count;
        WebPMemoryWriterClear(&buf);
    }
    cout<<endl;
}
