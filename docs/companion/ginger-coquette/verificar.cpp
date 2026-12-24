// Desde esta carpeta, ejecutar g++ -std=c++17 verificar.cpp -lpng -o /tmp/verificar-ginger
#include <png.h>
#include <algorithm>
#include <cstdio>
#include <stdexcept>
#include <string>
#include <vector>

struct Lamina {
    std::vector<unsigned char> rgba;
    int lado;
    explicit Lamina(const std::string& ruta, int n) : lado(n) {
        png_image p{};
        p.version = PNG_IMAGE_VERSION;
        if (!png_image_begin_read_from_file(&p, ruta.c_str())) throw std::runtime_error(ruta);
        if (p.width != 3u*n || p.height != 2u*n) throw std::runtime_error("Dimensiones de " + ruta);
        p.format = PNG_FORMAT_RGBA;
        rgba.resize(PNG_IMAGE_SIZE(p));
        if (!png_image_finish_read(&p, nullptr, rgba.data(), 0, nullptr)) throw std::runtime_error(ruta);
        png_image_free(&p);
    }
    int alfa(int k, int x, int y) const {
        return rgba[4*((k/3*lado+y)*3*lado + k%3*lado+x)+3];
    }
};

int main() {
    bool ok = true;
    puts("etapa,pose,margen_px512,borde_con_alfa,base_inferior_px384,look_inferior_px384,desvio_px384,iou_pct");
    for (std::string edad : {"bebe","adulta"}) {
        Lamina base("base-"+edad+".png",384), look("coquette-"+edad+".png",512);
        const char* ids[]={"M0","M1","M18","M4","M12",edad=="bebe"?"M2":"M21"};
        for (int k=0;k<6;k++) {
            int margen=512, borde=0, antes=0, despues=0, ambas=0, alguna=0;
            for (int y=0;y<512;y++) for (int x=0;x<512;x++) {
                int m = std::min({x,y,511-x,511-y});
                int a = look.alfa(k,x,y);
                int u = (x*3+1)/4, v = (y*3+1)/4;
                bool b = base.alfa(k,u,v)>12;
                if (b) antes = std::max(antes,v+1);
                if (a>12) { despues = std::max(despues,y+1); margen=std::min(margen,m); }
                borde += m==0 && a>0;
                ambas += b && a>12;
                alguna += b || a>12;
            }
            double delta = despues*.75-antes;
            printf("%s,%s,%d,%d,%d,%.2f,%.2f,%.2f\n",edad.c_str(),ids[k],margen,borde,antes,despues*.75,delta,100.*ambas/alguna);
            ok &= borde==0 && margen>=4 && despues>0 && std::abs(delta)<=4;
        }
    }
    return ok ? 0 : 1;
}
