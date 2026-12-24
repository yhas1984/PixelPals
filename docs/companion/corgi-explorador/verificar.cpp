#include <png.h>
#include <vector>
#include <cstdlib>
#include <string>
#include <cstdio>
#include <cassert>
#include <algorithm>
struct Sheet {
    png_image p{};
    std::vector<unsigned char> data;
    int side;
    Sheet(std::string name,int sz):side(sz) {
        p.version = PNG_IMAGE_VERSION;
        if(!png_image_begin_read_from_file(&p,name.c_str())) std::abort();
        p.format = PNG_FORMAT_RGBA;
        data.resize(PNG_IMAGE_SIZE(p));
        if(!png_image_finish_read(&p,nullptr,data.data(),0,nullptr)) std::abort();
        assert(p.width==3*sz && p.height==2*sz);
        png_image_free(&p);
    }
    int alpha(int k,int x,int y) const {
        return data[4*((y+(k/3)*side)*side*3+(k%3)*side+x)+3];
    }
};
int main(){
    std::puts("etapa,pose,margen_5pct_px,base_inferior_px,look_inferior_px,diferencia_px,iou_pct,pixeles_borde_con_alfa");
    for(std::string age:{"bebe","adulto"}){
        Sheet a("base-"+age+".png",256),b("explorador-"+age+".png",512);
        const char* ids[]={"M0","M20","M22","M11","M3","C19"};
        for(int k=0;k<6;k++){
            int margin=512,base=0,look=0,border=0,inter=0,uni=0;
            for(int y=0;y<512;y++)for(int x=0;x<512;x++){
                int m=std::min({x,y,511-x,511-y});
                bool old=a.alpha(k,x/2,y/2)>12,now=b.alpha(k,x,y)>12;
                if(old)base=std::max(base,y+1);
                if(now) {look=std::max(look,y+1);margin=std::min(margin,m);}
                if(m==0 && b.alpha(k,x,y)>0)border++;
                inter+=old&&now;uni+=old||now;
            }
            printf("%s,%s,%.1f,%.1f,%.1f,%.1f,%.2f,%d\n",age.c_str(),ids[k],margin/2.,base/2.,look/2.,(look-base)/2.,100.*inter/uni,border);
        }
    }
}
