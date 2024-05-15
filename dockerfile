FROM node:alpine

WORKDIR /app

ENV NO_UPDATE_NOTIFIER=true \
  PATH="/usr/lib/libreoffice/program:${PATH}" \
  PYTHONUNBUFFERED=1

RUN apk add --upgrade tesseract-ocr
RUN wget https://github.com/tesseract-ocr/tessdata/raw/main/eng.traineddata
RUN mv -v eng.traineddata /usr/share/tessdata/

# Install LibreOffice & Common Fonts
RUN apk --no-cache add bash libreoffice util-linux \
  font-droid-nonlatin font-droid ttf-dejavu ttf-freefont ttf-liberation && \
  rm -rf /var/cache/apk/*

COPY package*.json ./

RUN npm install --production

COPY . .

EXPOSE 3000

CMD [ "node", "app.js" ]