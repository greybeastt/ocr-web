const base_url = "https://table-ocr.onrender.com";
// const base_url = "http://127.10.10.10:8000/convert";

document.querySelector("form").addEventListener("submit", function (e) {
  e.preventDefault();

  const formData = new FormData();
  if (!document.querySelector('input[type="file"]').files[0]) {
    return;
  }
  const file = document.querySelector('input[type="file"]').files[0];

  // renametopdf
  formData.append("docxFile", file);

  fetch(base_url , {
    method: "POST",
    body: formData,
  })
    .then((response) => response.blob())
    .then((blob) => {
      const url = window.URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = file.name.split(".")[0] + ".docx";
      document.body.appendChild(a);
      a.click();
      window.URL.revokeObjectURL(url);
    });
});
