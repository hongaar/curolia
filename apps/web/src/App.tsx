import { ConfirmEmailPage } from "@/pages/confirm-email-page";
import { DevelopersPage } from "@/pages/developers-page";
import { ForgotPasswordPage } from "@/pages/forgot-password-page";
import { LoginPage } from "@/pages/login-page";
import { OpenSourceLicensesPage } from "@/pages/open-source-licenses-page";
import { ResetPasswordPage } from "@/pages/reset-password-page";
import { RootPage } from "@/pages/root-page";
import { DocumentRouteClasses } from "@/routes/document-route-classes";
import { DocumentTitle } from "@/routes/document-title";
import { LazyAppArea } from "@/routes/lazy-app-area";
import { NativePageRoute } from "@/routes/native-page-route";
import { ScrollToTop } from "@/routes/scroll-to-top";
import { UmamiNavigation } from "@/routes/umami-navigation";
import { audiencePaths, storyPaths } from "@curolia/site/content";
import {
  AudiencePage,
  StoryPage,
  ContactPageContent,
  OpenSourceMindsetPageContent,
  PluginsOverviewPageContent,
  PrivacyPolicyPageContent,
  TermsPageContent,
} from "@curolia/site/pages";
import { Navigate, Route, Routes } from "react-router-dom";

export default function App() {
  return (
    <>
      <DocumentRouteClasses />
      <DocumentTitle />
      <ScrollToTop />
      <UmamiNavigation />
      <Routes>
        <Route path="/" element={<RootPage />} />
        {audiencePaths.map((path) => (
          <Route
            key={path}
            path={path}
            element={<AudiencePage id={path.slice("/for/".length)} />}
          />
        ))}
        {storyPaths.map((path) => (
          <Route
            key={path}
            path={path}
            element={<StoryPage name={path.slice("/stories/".length)} />}
          />
        ))}
        <Route
          path="/contact"
          element={
            <NativePageRoute key="contact" name="text" page="contact">
              <ContactPageContent />
            </NativePageRoute>
          }
        />
        <Route
          path="/privacy"
          element={
            <NativePageRoute key="privacy" name="text" page="privacy">
              <PrivacyPolicyPageContent />
            </NativePageRoute>
          }
        />
        <Route
          path="/terms"
          element={
            <NativePageRoute key="terms" name="text" page="terms">
              <TermsPageContent />
            </NativePageRoute>
          }
        />
        <Route
          path="/open-source"
          element={
            <NativePageRoute key="openSource" name="text" page="openSource">
              <OpenSourceMindsetPageContent />
            </NativePageRoute>
          }
        />
        <Route
          path="/developers"
          element={
            <NativePageRoute
              key="developers"
              name="developers"
              page="developers"
            >
              <DevelopersPage />
            </NativePageRoute>
          }
        />
        <Route
          path="/plugins-overview"
          element={<PluginsOverviewPageContent />}
        />
        <Route
          path="/licenses"
          element={
            <NativePageRoute key="licenses" name="licenses" page="licenses">
              <OpenSourceLicensesPage />
            </NativePageRoute>
          }
        />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/forgot-password" element={<ForgotPasswordPage />} />
        <Route path="/confirm-email" element={<ConfirmEmailPage />} />
        <Route path="/reset-password" element={<ResetPasswordPage />} />
        <Route
          path="/signup"
          element={<Navigate to="/login?tab=signup" replace />}
        />
        <Route path="*" element={<LazyAppArea />} />
      </Routes>
    </>
  );
}
