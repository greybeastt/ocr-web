const base_url = "https://table-ocr.onrender.com";
// const base_url = "http://127.10.10.10:8000";

document.querySelector("form").addEventListener("submit", function (e) {
  e.preventDefault();

  const formData = new FormData();
  const fileInput = document.querySelector('input[type="file"]');

  // Check if a file is selected
  if (!fileInput.files.length) {
    alert("Please select a file to convert.");
    return;
  }

  const file = fileInput.files[0];

  // Check for supported file type
  if (!file.type.startsWith("application/pdf")) {
    alert("Unsupported file format. Please select a PDF file.");
    return;
  }

  formData.append("docxFile", file);

  fetch(base_url + "/convert", {
    method: "POST",
    body: formData,
  })
    .then((response) => {
      if (!response.ok) {
        throw new Error(`Error converting file: ${response.statusText}`);
      }
      return response.blob();
    })
    .then((blob) => {
      const url = window.URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = file.name.split(".")[0] + ".docx";
      document.body.appendChild(a);
      a.click();
      window.URL.revokeObjectURL(url);
    })
    .catch((error) => {
      alert("Error during conversion: " + error.message);
    });
});
