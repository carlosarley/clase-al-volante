# Regenera C:\cav-promo\src (cuadros 30 fps de las grabaciones) usados por render.py
G="C:/Users/Carlos Tamayo/Documents/01 Proyectos IA/the-architect-app/the-architect/apps/clase-al-volante/tutorial/grabacion"
mkdir -p /c/cav-promo/src && cd /c/cav-promo/src
ex(){ mkdir -p $1; ffmpeg -v error -y -ss $3 -t $4 -i "$G/$2.mp4" -vf fps=30 -q:v 2 -start_number 0 $1/%05d.jpg; }
ex a10 E10 4.5 3.5; ex a12h E12 6 3; ex a12c E12 16 5.5; ex a12o E12 31 5; ex a16 E16 0 5; ex a16l E16 15 4; ex a18 E18 0 4.2
