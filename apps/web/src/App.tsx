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
import { ScrollToTop } from "@/routes/scroll-to-top";
import { SmallPages } from "@/routes/small-pages";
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
        <Route element={<SmallPages />}>
          <Route path="/contact" element={<ContactPageContent />} />
          <Route path="/privacy" element={<PrivacyPolicyPageContent />} />
          <Route path="/terms" element={<TermsPageContent />} />
          <Route
            path="/open-source"
            element={<OpenSourceMindsetPageContent />}
          />
          <Route path="/developers" element={<DevelopersPage />} />
          <Route path="/licenses" element={<OpenSourceLicensesPage />} />
        </Route>
        <Route
          path="/plugins-overview"
          element={<PluginsOverviewPageContent />}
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
