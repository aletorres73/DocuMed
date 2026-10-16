import * as admin from "firebase-admin";
import {defineSecret} from "firebase-functions/params";

admin.initializeApp();

// Le decimos a Firestore que ignore cualquier valor "undefined"
export const db = admin.firestore();
db.settings({ignoreUndefinedProperties: true});

// Secreto compartido por todas las funciones que usan Gemini
export const geminiApiKey = defineSecret("GEMINI_API_KEY");
