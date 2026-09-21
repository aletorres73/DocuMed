import * as functions from "firebase-functions";
import * as admin from "firebase-admin";
import * as path from "path";
import * as os from "os";
import * as fs from "fs";
import sharp from "sharp";

admin.initializeApp();

export const generateThumbnail = functions.storage.object().onFinalize(async (object) => {
  const filePath = object.name;
  if (!filePath) return;

  const fileName = path.basename(filePath);
  if (fileName.includes("_thumb")) {
    console.log("Already a thumbnail. Exiting function.");
    return;
  }

  const pathParts = filePath.split("/");
  if (pathParts.length < 8 || pathParts[0] !== "tenants") {
    console.log("Not an evolution image path structure.");
    return;
  }

  const tenantId = pathParts[1];
  const clientId = pathParts[3];
  const evolutionId = pathParts[5];

  const bucket = admin.storage().bucket(object.bucket);
  const tempFilePath = path.join(os.tmpdir(), fileName);
  const thumbFileName = `${path.parse(fileName).name}_thumb${path.extname(fileName)}`;
  const tempThumbPath = path.join(os.tmpdir(), thumbFileName);

  await bucket.file(filePath).download({ destination: tempFilePath });

  await sharp(tempFilePath)
    .resize(300, 300, { fit: "inside" })
    .toFile(tempThumbPath);

  const thumbStoragePath = path.join(path.dirname(filePath), thumbFileName);
  await bucket.upload(tempThumbPath, {
    destination: thumbStoragePath,
    metadata: { contentType: object.contentType }
  });

  fs.unlinkSync(tempFilePath);
  fs.unlinkSync(tempThumbPath);

  const originalFile = bucket.file(filePath);
  const thumbFile = bucket.file(thumbStoragePath);

  const [originalUrl] = await originalFile.getSignedUrl({ action: "read", expires: "03-09-2499" });
  const [thumbUrl] = await thumbFile.getSignedUrl({ action: "read", expires: "03-09-2499" });

  const evoRef = admin.firestore()
    .collection("tenants").doc(tenantId)
    .collection("clients").doc(clientId)
    .collection("evolutions").doc(evolutionId);

  await evoRef.update({
    images: admin.firestore.FieldValue.arrayUnion({
      original: originalUrl,
      thumbnail: thumbUrl
    })
  });

  console.log(`Thumbnail successfully generated and Firestore document updated for ${evolutionId}`);
});
