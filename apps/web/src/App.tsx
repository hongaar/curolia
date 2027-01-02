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
import { UmamiNavigation } from "@/routes/umami-navigation";
import { audiencePaths, storyPaths } from "@curolia/site/content";
import {
  AudiencePage,
  StoryPage,
  ContactPageContent,
  DeleteAccountInfoPageContent,
  OpenSourceMindsetPageContent,
  PluginsOverviewPageContent,
  PrivacyPolicyPageContent,
  TermsPageContent,
  useSignInLink,
} from "@curolia/site/pages";
import { Navigate, Route, Routes } from "react-router-dom";

function SignUpRedirect() {
  return <Navigate to={useSignInLink()("/login?tab=signup")} replace />;
}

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
        <Route path="/contact" element={<ContactPageContent />} />
        <Route path="/privacy" element={<PrivacyPolicyPageContent />} />
        <Route path="/terms" element={<TermsPageContent />} />
        <Route path="/open-source" element={<OpenSourceMindsetPageContent />} />
        <Route
          path="/delete-account"
          element={<DeleteAccountInfoPageContent />}
        />
        <Route path="/developers" element={<DevelopersPage />} />
        <Route path="/licenses" element={<OpenSourceLicensesPage />} />
        <Route
          path="/plugins-overview"
          element={<PluginsOverviewPageContent />}
        />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/forgot-password" element={<ForgotPasswordPage />} />
        <Route path="/confirm-email" element={<ConfirmEmailPage />} />
        <Route path="/reset-password" element={<ResetPasswordPage />} />
        <Route path="/signup" element={<SignUpRedirect />} />
        <Route path="*" element={<LazyAppArea />} />
      </Routes>
    </>
  );
}
